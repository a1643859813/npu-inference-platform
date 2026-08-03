package com.example.demo.vo;

import java.util.List;

public class RagResponse {

    private String answer;

    private List<SourceVO> sources;

    private Long conversationId;

    public RagResponse(Long conversationId, String answer, List<SourceVO> sources) {
        this.answer = answer;
        this.sources = sources;
        this.conversationId = conversationId;
    }

    public String getAnswer() {
        return answer;
    }

    public List<SourceVO> getSources() {
        return sources;
    }
    public Long getConversationId() {return conversationId;}
}
