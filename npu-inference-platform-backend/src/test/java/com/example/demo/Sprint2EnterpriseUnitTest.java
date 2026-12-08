package com.example.demo;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.demo.common.TaskType;
import com.example.demo.entity.AgentPendingConfirmation;
import com.example.demo.entity.DeploymentTask;
import com.example.demo.entity.ModelConversionTask;
import com.example.demo.mapper.AgentPendingConfirmationMapper;
import com.example.demo.mapper.DeploymentTaskMapper;
import com.example.demo.mapper.ModelConversionTaskMapper;
import com.example.demo.mq.AsyncTaskDlqService;
import com.example.demo.mq.AsyncTaskMessage;
import com.example.demo.mq.AsyncTaskReceiptVO;
import com.example.demo.mq.RabbitMqConfig;
import com.example.demo.mq.TaskDeadLetter;
import com.example.demo.mq.TaskDeadLetterMapper;
import com.example.demo.observability.ModelForgeMetrics;
import com.example.demo.service.AgentConfirmationService;
import com.example.demo.service.AgentTraceService;
import com.example.demo.service.TaskStatusLogService;
import com.example.demo.service.ToolExecutorService;
import com.example.demo.vo.AgentPendingConfirmationVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Sprint2EnterpriseUnitTest {

    @BeforeAll
    static void initMybatisPlusCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, DeploymentTask.class);
        TableInfoHelper.initTableInfo(assistant, ModelConversionTask.class);
        TableInfoHelper.initTableInfo(assistant, TaskDeadLetter.class);
        TableInfoHelper.initTableInfo(assistant, AgentPendingConfirmation.class);
    }

    @Test
    void modelForgeMetricsRecordsCountersAndTimer() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ModelForgeMetrics metrics = new ModelForgeMetrics(registry);

        metrics.recordTaskSubmitted("deployment");
        metrics.recordTaskCompleted("deployment", "success", 250L);
        metrics.recordDlqMessage("deployment");
        metrics.recordDlqReplay("deployment");
        metrics.recordWatchdogRecovered(2);
        metrics.recordMinioUpload(false);
        metrics.recordMinioUpload(true);

        assertEquals(1.0, registry.get("modelforge_async_tasks_submitted_total").tag("task_type", "DEPLOYMENT").counter().count());
        assertEquals(1.0, registry.get("modelforge_async_tasks_completed_total").tag("task_type", "DEPLOYMENT").tag("status", "SUCCESS").counter().count());
        assertEquals(1L, registry.get("modelforge_async_task_duration_seconds").tag("task_type", "DEPLOYMENT").timer().count());
        assertEquals(1.0, registry.get("modelforge_dlq_messages_total").tag("task_type", "DEPLOYMENT").counter().count());
        assertEquals(1.0, registry.get("modelforge_dlq_replays_total").tag("task_type", "DEPLOYMENT").counter().count());
        assertEquals(2.0, registry.get("modelforge_watchdog_recovered_total").counter().count());
        assertEquals(2.0, registry.get("modelforge_minio_uploads_total").counter().count());
        assertEquals(1.0, registry.get("modelforge_minio_dedup_hits_total").counter().count());
    }

    @Test
    void asyncTaskDlqServiceRecordsAndReplaysDeploymentTask() {
        TaskDeadLetterMapper dlqMapper = mock(TaskDeadLetterMapper.class);
        DeploymentTaskMapper depMapper = mock(DeploymentTaskMapper.class);
        ModelConversionTaskMapper convMapper = mock(ModelConversionTaskMapper.class);
        TaskStatusLogService logService = mock(TaskStatusLogService.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        ObjectMapper objectMapper = new ObjectMapper();
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ModelForgeMetrics metrics = new ModelForgeMetrics(registry);

        AsyncTaskDlqService dlqService = new AsyncTaskDlqService(
                dlqMapper, depMapper, convMapper, logService, rabbitTemplate, objectMapper, metrics
        );

        AsyncTaskMessage msg = new AsyncTaskMessage(
                "DEPLOYMENT", 88L, 7L, 2L, "SIMULATED_CLUSTER", "async-inputs/user-7/x.jpg", "x.jpg", "req-old"
        );
        TaskDeadLetter saved = dlqService.recordDeadLetter(msg, "exhausted retries");
        assertNotNull(saved);
        assertEquals("PENDING", saved.getStatus());
        verify(dlqMapper).insert(any(TaskDeadLetter.class));

        saved.setId(5L);
        DeploymentTask failedDep = new DeploymentTask();
        failedDep.setId(88L);
        failedDep.setUserId(7L);
        failedDep.setStatus("FAILED");

        when(dlqMapper.selectById(5L)).thenReturn(saved);
        when(depMapper.selectById(88L)).thenReturn(failedDep);
        when(depMapper.update(isNull(), any())).thenReturn(1);

        AsyncTaskReceiptVO receipt = dlqService.replay(7L, 5L);
        assertEquals("QUEUED", receipt.status());
        assertEquals(88L, receipt.taskId());
        assertEquals("REPLAYED", saved.getStatus());
        assertEquals(1, saved.getReplayCount());

        verify(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.TASK_EXCHANGE), eq(RabbitMqConfig.TASK_ROUTING_KEY), any(AsyncTaskMessage.class));
        verify(dlqMapper).updateById(saved);
        verify(logService).record(eq(7L), eq(TaskType.DEPLOYMENT), eq(88L), eq("DEAD_LETTER"), eq("QUEUED"), anyString());
        assertEquals(1.0, registry.get("modelforge_dlq_replays_total").tag("task_type", "DEPLOYMENT").counter().count());
    }

    @Test
    void agentConfirmationServiceListPendingExpiresOverdueEntries() {
        AgentPendingConfirmationMapper mapper = mock(AgentPendingConfirmationMapper.class);
        ToolExecutorService toolExecutor = mock(ToolExecutorService.class);
        AgentTraceService traceService = mock(AgentTraceService.class);

        AgentPendingConfirmation active = new AgentPendingConfirmation();
        active.setConfirmToken("tok-active");
        active.setUserId(7L);
        active.setToolName("DeploymentTool.delete");
        active.setRiskLevel("DELETE");
        active.setStatus("PENDING");
        active.setUserMessage("删除旧部署");
        active.setCreatedTime(LocalDateTime.now().minusMinutes(1));
        active.setExpireTime(LocalDateTime.now().plusMinutes(4));

        AgentPendingConfirmation expired = new AgentPendingConfirmation();
        expired.setConfirmToken("tok-expired");
        expired.setUserId(7L);
        expired.setToolName("ModelTool.delete");
        expired.setRiskLevel("DELETE");
        expired.setStatus("PENDING");
        expired.setUserMessage("删除旧模型");
        expired.setCreatedTime(LocalDateTime.now().minusMinutes(10));
        expired.setExpireTime(LocalDateTime.now().minusMinutes(5));

        when(mapper.selectList(any())).thenReturn(List.of(active, expired));

        AgentConfirmationService service = new AgentConfirmationService(mapper, toolExecutor, traceService, new ObjectMapper());
        List<AgentPendingConfirmationVO> pending = service.listPending(7L);

        assertEquals(1, pending.size());
        assertEquals("tok-active", pending.get(0).getConfirmToken());
        assertEquals("EXPIRED", expired.getStatus());
        verify(mapper).updateById(expired);
    }
}
