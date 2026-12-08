package com.example.demo.mq;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.demo.common.TaskType;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.exception.BusinessException;
import com.example.demo.lock.DistributedLockService;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.observability.ModelForgeMetrics;
import com.example.demo.service.TaskStatusLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Watchdog scheduler that recovers stale RUNNING tasks stuck beyond the configured timeout
 * using Redisson distributed lock coordination and DB CAS state transitions.
 */
@Component
public class StaleTaskRecoveryScheduler {

    private static final Logger log = LoggerFactory.getLogger(StaleTaskRecoveryScheduler.class);
    private static final String WATCHDOG_LOCK_KEY = "scheduler:stale-task-watchdog";

    private final DeploymentTaskMapper deploymentTaskMapper;
    private final ModelConversionTaskMapper modelConversionTaskMapper;
    private final TaskStatusLogService taskStatusLogService;
    private final DistributedLockService distributedLockService;
    private final ModelForgeMetrics metrics;

    @Value("${npu.task.watchdog-enabled:true}")
    private boolean watchdogEnabled = true;

    @Value("${npu.task.stale-timeout-minutes:10}")
    private long staleTimeoutMinutes = 10L;

    @Autowired
    public StaleTaskRecoveryScheduler(DeploymentTaskMapper deploymentTaskMapper,
                                      ModelConversionTaskMapper modelConversionTaskMapper,
                                      TaskStatusLogService taskStatusLogService,
                                      ObjectProvider<DistributedLockService> distributedLockServiceProvider,
                                      ObjectProvider<ModelForgeMetrics> metricsProvider) {
        this(deploymentTaskMapper, modelConversionTaskMapper, taskStatusLogService,
                distributedLockServiceProvider == null ? null : distributedLockServiceProvider.getIfAvailable(),
                metricsProvider == null ? null : metricsProvider.getIfAvailable());
    }

    public StaleTaskRecoveryScheduler(DeploymentTaskMapper deploymentTaskMapper,
                                      ModelConversionTaskMapper modelConversionTaskMapper,
                                      TaskStatusLogService taskStatusLogService,
                                      DistributedLockService distributedLockService) {
        this(deploymentTaskMapper, modelConversionTaskMapper, taskStatusLogService, distributedLockService, null);
    }

    public StaleTaskRecoveryScheduler(DeploymentTaskMapper deploymentTaskMapper,
                                      ModelConversionTaskMapper modelConversionTaskMapper,
                                      TaskStatusLogService taskStatusLogService,
                                      DistributedLockService distributedLockService,
                                      ModelForgeMetrics metrics) {
        this.deploymentTaskMapper = deploymentTaskMapper;
        this.modelConversionTaskMapper = modelConversionTaskMapper;
        this.taskStatusLogService = taskStatusLogService;
        this.distributedLockService = distributedLockService;
        this.metrics = metrics;
    }

    @Scheduled(fixedDelayString = "${npu.task.watchdog-interval-ms:60000}", initialDelayString = "30000")
    public void scheduledRecoverStaleTasks() {
        if (!watchdogEnabled) {
            return;
        }
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(Math.max(1L, staleTimeoutMinutes));
        if (distributedLockService != null) {
            try {
                distributedLockService.tryLockAndRun(WATCHDOG_LOCK_KEY, 0, 50, () -> recoverStaleTasksBefore(cutoff));
            } catch (BusinessException lockBusyOrRedisUnavailable) {
                log.debug("Watchdog skipped or lock contention: {}", lockBusyOrRedisUnavailable.getMessage());
            }
            return;
        }
        recoverStaleTasksBefore(cutoff);
    }

    /**
     * Marks any RUNNING deployment/conversion tasks older than {@code cutoff} as FAILED via CAS.
     *
     * @return total recovered task count
     */
    public int recoverStaleTasksBefore(LocalDateTime cutoff) {
        LocalDateTime now = LocalDateTime.now();
        int recovered = 0;

        List<DeploymentTask> staleDeployments = deploymentTaskMapper.selectList(
                new LambdaQueryWrapper<DeploymentTask>()
                        .eq(DeploymentTask::getStatus, "RUNNING")
                        .and(w -> w.lt(DeploymentTask::getStartedTime, cutoff)
                                .or(o -> o.isNull(DeploymentTask::getStartedTime)
                                        .lt(DeploymentTask::getCreatedTime, cutoff)))
        );

        String message = "Watchdog timeout: task exceeded " + Math.max(1L, staleTimeoutMinutes) + " minutes in RUNNING state";
        for (DeploymentTask task : staleDeployments) {
            int updated = deploymentTaskMapper.update(
                    null,
                    new LambdaUpdateWrapper<DeploymentTask>()
                            .eq(DeploymentTask::getId, task.getId())
                            .eq(DeploymentTask::getStatus, "RUNNING")
                            .set(DeploymentTask::getStatus, "FAILED")
                            .set(DeploymentTask::getErrorMessage, message)
                            .set(DeploymentTask::getFinishedTime, now)
            );
            if (updated > 0) {
                recovered++;
                taskStatusLogService.record(task.getUserId(), TaskType.DEPLOYMENT, task.getId(),
                        "RUNNING", "FAILED", message);
                log.warn("Recovered stale deployment task id={} userId={}", task.getId(), task.getUserId());
            }
        }

        List<ModelConversionTask> staleConversions = modelConversionTaskMapper.selectList(
                new LambdaQueryWrapper<ModelConversionTask>()
                        .eq(ModelConversionTask::getStatus, "RUNNING")
                        .and(w -> w.lt(ModelConversionTask::getStartedTime, cutoff)
                                .or(o -> o.isNull(ModelConversionTask::getStartedTime)
                                        .lt(ModelConversionTask::getCreatedTime, cutoff)))
        );

        for (ModelConversionTask task : staleConversions) {
            int updated = modelConversionTaskMapper.update(
                    null,
                    new LambdaUpdateWrapper<ModelConversionTask>()
                            .eq(ModelConversionTask::getId, task.getId())
                            .eq(ModelConversionTask::getStatus, "RUNNING")
                            .set(ModelConversionTask::getStatus, "FAILED")
                            .set(ModelConversionTask::getErrorMessage, message)
                            .set(ModelConversionTask::getFinishedTime, now)
                            .set(ModelConversionTask::getUpdatedTime, now)
            );
            if (updated > 0) {
                recovered++;
                taskStatusLogService.record(task.getUserId(), TaskType.CONVERSION, task.getId(),
                        "RUNNING", "FAILED", message);
                log.warn("Recovered stale conversion task id={} userId={}", task.getId(), task.getUserId());
            }
        }

        if (metrics != null && recovered > 0) {
            metrics.recordWatchdogRecovered(recovered);
        }
        return recovered;
    }
}
