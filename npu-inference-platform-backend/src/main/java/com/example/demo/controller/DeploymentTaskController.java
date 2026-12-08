package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.service.DeploymentTaskService;
import com.example.demo.vo.DeploymentTaskVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * NPU 部署/推理任务接口。
 */
@RestController
@RequestMapping("/deployments")
public class DeploymentTaskController {

    private final DeploymentTaskService deploymentTaskService;

    public DeploymentTaskController(DeploymentTaskService deploymentTaskService) {
        this.deploymentTaskService = deploymentTaskService;
    }

    /**
     * 创建并执行一次 SAR 远程推理任务。
     *
     * POST /deployments/sar/remote
     *
     * form-data:
     * modelVersionId: 1
     * file: xxx.jpg
     */
    @PostMapping(
            value = "/sar/remote",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Result<DeploymentTaskVO> runSarRemote(
            @RequestParam("modelVersionId") Long modelVersionId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "runtimeMode", required = false) String runtimeMode,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(deploymentTaskService.runSarRemoteTask(
                currentUserId,
                modelVersionId,
                file,
                runtimeMode
        ));
    }

    /**
     * 查询部署/推理任务列表。
     *
     * GET /deployments
     */
    @GetMapping
    public Result<List<DeploymentTaskVO>> list(HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(deploymentTaskService.listTasks(currentUserId));
    }

    /**
     * 查询部署/推理任务详情。
     *
     * GET /deployments/{id}
     */
    @GetMapping("/{id}")
    public Result<DeploymentTaskVO> detail(@PathVariable("id") Long id,
                                           HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(deploymentTaskService.getTaskDetail(currentUserId, id));
    }
}