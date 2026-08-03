package com.example.demo.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.demo.entity.AgentPendingConfirmation;
import org.apache.ibatis.annotations.Mapper;

/**
 * Agent 危险操作待确认记录 Mapper。
 */
@Mapper
public interface AgentPendingConfirmationMapper extends BaseMapper<AgentPendingConfirmation> {
}
