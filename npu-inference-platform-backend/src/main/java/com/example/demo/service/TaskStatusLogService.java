package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.common.TaskType;
import com.example.demo.entity.TaskStatusLog;
import com.example.demo.mapper.TaskStatusLogMapper;
import com.example.demo.vo.TaskStatusLogVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class TaskStatusLogService {

    private static final Logger log = LoggerFactory.getLogger(TaskStatusLogService.class);

    private final TaskStatusLogMapper taskStatusLogMapper;

    public TaskStatusLogService(TaskStatusLogMapper taskStatusLogMapper) {
        this.taskStatusLogMapper = taskStatusLogMapper;
    }

    public void record(Long userId, TaskType taskType, Long taskId,
                       String fromStatus, String toStatus, String message) {
        if (userId == null || taskType == null || taskId == null || toStatus == null || toStatus.isBlank()) {
            return;
        }

        try {
            TaskStatusLog statusLog = new TaskStatusLog();
            statusLog.setUserId(userId);
            statusLog.setTaskType(taskType.name());
            statusLog.setTaskId(taskId);
            statusLog.setFromStatus(fromStatus);
            statusLog.setToStatus(toStatus);
            statusLog.setMessage(message);
            statusLog.setCreatedTime(LocalDateTime.now());
            taskStatusLogMapper.insert(statusLog);
        } catch (Exception e) {
            log.warn("record task status log failed, taskType={}, taskId={}, toStatus={}",
                    taskType, taskId, toStatus, e);
        }
    }

    public List<TaskStatusLogVO> list(Long userId, TaskType taskType, Long taskId) {
        LambdaQueryWrapper<TaskStatusLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskStatusLog::getUserId, userId)
                .eq(TaskStatusLog::getTaskType, taskType.name())
                .eq(TaskStatusLog::getTaskId, taskId)
                .orderByAsc(TaskStatusLog::getCreatedTime)
                .orderByAsc(TaskStatusLog::getId);

        return taskStatusLogMapper.selectList(wrapper)
                .stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private TaskStatusLogVO toVO(TaskStatusLog statusLog) {
        return new TaskStatusLogVO(
                statusLog.getId(),
                statusLog.getTaskType(),
                statusLog.getTaskId(),
                statusLog.getFromStatus(),
                statusLog.getToStatus(),
                statusLog.getMessage(),
                statusLog.getCreatedTime()
        );
    }
}
