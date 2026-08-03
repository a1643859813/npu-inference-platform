package com.example.demo.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.demo.entity.RagConversation;
import com.example.demo.entity.RagMessage;
import com.example.demo.exception.BusinessException;
import com.example.demo.mapper.RagConversationMapper;
import com.example.demo.mapper.RagMessageMapper;
import com.example.demo.vo.RagConversationVO;
import com.example.demo.vo.RagMessageVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * RAG 会话管理服务。
 *
 * 负责：
 * 1. 查询当前用户的会话列表
 * 2. 查询某个会话的消息记录
 * 3. 删除某个会话
 */
@Service
public class RagConversationService {

    private final RagConversationMapper ragConversationMapper;

    private final RagMessageMapper ragMessageMapper;

    public RagConversationService(RagConversationMapper ragConversationMapper,
                                  RagMessageMapper ragMessageMapper) {
        this.ragConversationMapper = ragConversationMapper;
        this.ragMessageMapper = ragMessageMapper;
    }

    /**
     * 查询当前用户的 RAG 会话列表。
     */
    public List<RagConversationVO> listConversations(Long userId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        LambdaQueryWrapper<RagConversation> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(RagConversation::getUserId, userId)
                .orderByDesc(RagConversation::getUpdatedTime);

        List<RagConversation> conversations = ragConversationMapper.selectList(wrapper);

        return conversations.stream()
                .map(conversation -> new RagConversationVO(
                        conversation.getId(),
                        conversation.getTitle(),
                        conversation.getCreatedTime(),
                        conversation.getUpdatedTime()
                ))
                .collect(Collectors.toList());
    }

    /**
     * 查询某个会话的消息列表。
     */
    public List<RagMessageVO> listMessages(Long userId, Long conversationId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (conversationId == null || conversationId <= 0) {
            throw new BusinessException("会话 id 不合法");
        }

        RagConversation conversation = ragConversationMapper.selectById(conversationId);

        if (conversation == null) {
            throw new BusinessException("会话不存在");
        }

        /**
         * 权限校验：
         * 只能查看自己的会话。
         */
        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权访问该会话");
        }

        LambdaQueryWrapper<RagMessage> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(RagMessage::getUserId, userId)
                .eq(RagMessage::getConversationId, conversationId)
                .orderByAsc(RagMessage::getCreatedTime);

        List<RagMessage> messages = ragMessageMapper.selectList(wrapper);

        return messages.stream()
                .map(message -> new RagMessageVO(
                        message.getId(),
                        message.getConversationId(),
                        message.getRole(),
                        message.getContent(),
                        message.getCreatedTime()
                ))
                .collect(Collectors.toList());
    }

    /**
     * 删除某个 RAG 会话。
     *
     * 删除顺序：
     * 1. 先删除 rag_message
     * 2. 再删除 rag_conversation
     */
    public void deleteConversation(Long userId, Long conversationId) {

        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }

        if (conversationId == null || conversationId <= 0) {
            throw new BusinessException("会话 id 不合法");
        }

        RagConversation conversation = ragConversationMapper.selectById(conversationId);

        if (conversation == null) {
            throw new BusinessException("会话不存在");
        }

        if (!conversation.getUserId().equals(userId)) {
            throw new BusinessException("无权删除该会话");
        }

        /**
         * 1. 删除该会话下的所有消息。
         */
        LambdaQueryWrapper<RagMessage> messageWrapper = new LambdaQueryWrapper<>();

        messageWrapper.eq(RagMessage::getUserId, userId)
                .eq(RagMessage::getConversationId, conversationId);

        ragMessageMapper.delete(messageWrapper);

        /**
         * 2. 删除会话本身。
         */
        ragConversationMapper.deleteById(conversationId);
    }
}