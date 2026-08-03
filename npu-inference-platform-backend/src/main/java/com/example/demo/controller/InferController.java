package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.NpuInferService;
import com.example.demo.vo.SarInferResponse;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.example.demo.config.NpuRemoteProperties;
import com.example.demo.remote.RemoteBoardClient;
import com.example.demo.remote.RemoteCommandResult;
/**
 * NPU / SAR 推理接口。
 */
@RestController
@RequestMapping("/infer")
public class InferController {

    private final NpuInferService npuInferService;
    private final RemoteBoardClient remoteBoardClient;
    private final NpuRemoteProperties npuRemoteProperties;
    public InferController(NpuInferService npuInferService,
                           RemoteBoardClient remoteBoardClient,
                           NpuRemoteProperties npuRemoteProperties) {
        this.npuInferService = npuInferService;
        this.remoteBoardClient = remoteBoardClient;
        this.npuRemoteProperties = npuRemoteProperties;
    }

    /**
     * Mock 版 SAR 图像识别接口。
     *
     * POST /infer/sar/mock
     *
     * form-data:
     * file: xxx.jpg / xxx.png
     */
    @PostMapping(
            value = "/sar/mock",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Result<SarInferResponse> mockSarInfer(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {

        /**
         * 当前接口默认需要登录。
         * 如果你的拦截器没有放行 /infer/**，
         * 那么这里会自动被登录拦截器保护。
         */
        Long currentUserId = (Long) request.getAttribute("currentUserId");

        if (currentUserId == null || currentUserId <= 0) {
            throw new RuntimeException("用户未登录");
        }

        SarInferResponse response = npuInferService.mockAnalyze(file);

        return Result.success(response);
    }
    @GetMapping("/sar/manual")
    public Result<SarInferResponse> manualSarInfer(
            @RequestParam("imageName") String imageName,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        SarInferResponse response = npuInferService.manualAnalyzeByImageName(
                currentUserId,
                imageName
        );

        return Result.success(response);
    }
    @GetMapping("/npu/ping")
    public Result<RemoteCommandResult> pingNpu() {

        RemoteCommandResult result = remoteBoardClient.execute(
                "pwd && ls",
                npuRemoteProperties.getTimeoutSeconds()
        );

        return Result.success(result);
    }
    @PostMapping(
            value = "/sar/remote",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Result<SarInferResponse> remoteSarInfer(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        SarInferResponse response = npuInferService.remoteAnalyze(
                currentUserId,
                file
        );

        return Result.success(response);
    }
}