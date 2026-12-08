package com.example.demo.mq;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskOutboxMessageMapper extends BaseMapper<TaskOutboxMessage> {
}
