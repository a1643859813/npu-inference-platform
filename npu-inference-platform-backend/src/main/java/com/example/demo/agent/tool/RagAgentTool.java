package com.example.demo.agent.tool;

import com.example.demo.service.RagService;
import com.example.demo.vo.SourceVO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RagAgentTool {

    private final RagService ragService;

    public RagAgentTool(RagService ragService) {
        this.ragService = ragService;
    }

    public List<SourceVO> searchKnowledge(Long userId, String query) {
        return ragService.searchSources(userId, query, 5);
    }
}
