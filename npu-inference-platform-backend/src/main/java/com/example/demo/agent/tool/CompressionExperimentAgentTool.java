package com.example.demo.agent.tool;

import com.example.demo.agent.vo.CompressionExperimentSummaryVO;
import com.example.demo.service.CompressionExperimentService;
import com.example.demo.vo.CompressionExperimentReportVO;
import com.example.demo.vo.CompressionExperimentVO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CompressionExperimentAgentTool {

    private final CompressionExperimentService compressionExperimentService;

    public CompressionExperimentAgentTool(CompressionExperimentService compressionExperimentService) {
        this.compressionExperimentService = compressionExperimentService;
    }

    public List<CompressionExperimentVO> listCompressionExperiments(Long userId, String status, String method) {
        return compressionExperimentService.list(userId, status, method);
    }

    public CompressionExperimentReportVO getCompressionExperimentReport(Long userId, Long experimentId) {
        return compressionExperimentService.report(userId, experimentId);
    }

    public CompressionExperimentSummaryVO summarizeCompressionExperiment(Long userId, Long experimentId) {
        CompressionExperimentReportVO report = getCompressionExperimentReport(userId, experimentId);
        CompressionExperimentSummaryVO summary = new CompressionExperimentSummaryVO();
        summary.setExperimentId(report.getId());
        summary.setExperimentName(report.getExperimentName());
        summary.setMethod(report.getMethod());
        summary.setPruneRatio(report.getPruneRatio());
        summary.setQuantType(report.getQuantType());
        summary.setOriginalSizeMb(report.getOriginalSizeMb());
        summary.setCompressedSizeMb(report.getCompressedSizeMb());
        summary.setCompressionRate(report.getCompressionRate());
        summary.setAccuracyBefore(report.getAccuracyBefore());
        summary.setAccuracyAfter(report.getAccuracyAfter());
        summary.setAccuracyDrop(report.getAccuracyDrop());
        summary.setLatencyBeforeMs(report.getLatencyBeforeMs());
        summary.setLatencyAfterMs(report.getLatencyAfterMs());
        summary.setLatencySpeedup(report.getLatencySpeedup());
        summary.setConclusion(report.getAutoConclusion());
        return summary;
    }
}
