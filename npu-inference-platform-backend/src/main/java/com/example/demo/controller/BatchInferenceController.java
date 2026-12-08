package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.BatchInferenceService;
import com.example.demo.vo.BatchInferenceDetailVO;
import com.example.demo.vo.BatchInferenceTaskVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/batch-inferences")
public class BatchInferenceController {

    private final BatchInferenceService batchInferenceService;

    public BatchInferenceController(BatchInferenceService batchInferenceService) {
        this.batchInferenceService = batchInferenceService;
    }

    @PostMapping(
            value = "/sar/remote",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Result<BatchInferenceDetailVO> runSarRemoteBatch(
            @RequestParam("modelVersionId") Long modelVersionId,
            @RequestParam(value = "taskName", required = false) String taskName,
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "runtimeMode", required = false) String runtimeMode,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(batchInferenceService.runSarRemoteBatch(
                currentUserId,
                modelVersionId,
                taskName,
                files,
                runtimeMode
        ));
    }

    @GetMapping
    public Result<List<BatchInferenceTaskVO>> list(HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(batchInferenceService.listTasks(currentUserId));
    }

    @GetMapping("/{id}")
    public Result<BatchInferenceDetailVO> detail(@PathVariable("id") Long id,
                                                 HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(batchInferenceService.getBatchDetail(currentUserId, id));
    }
}
