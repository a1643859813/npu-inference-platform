package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.runtime.RuntimeExecutorRegistry;
import com.example.demo.runtime.RuntimeHealthVO;
import com.example.demo.runtime.RuntimeInfoVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Compute runtime discovery and health check endpoints.
 */
@RestController
@RequestMapping("/runtimes")
public class ComputeRuntimeController {

    private final RuntimeExecutorRegistry runtimeExecutorRegistry;

    public ComputeRuntimeController(RuntimeExecutorRegistry runtimeExecutorRegistry) {
        this.runtimeExecutorRegistry = runtimeExecutorRegistry;
    }

    @GetMapping
    public Result<List<RuntimeInfoVO>> listRuntimes() {
        return Result.success(runtimeExecutorRegistry.listRuntimes());
    }

    @GetMapping("/{type}/health")
    public Result<RuntimeHealthVO> healthCheck(@PathVariable("type") String type) {
        return Result.success(runtimeExecutorRegistry.healthCheck(type));
    }
}
