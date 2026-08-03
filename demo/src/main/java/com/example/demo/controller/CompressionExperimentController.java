package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.dto.CreateCompressionExperimentRequest;
import com.example.demo.dto.UpdateCompressionExperimentRequest;
import com.example.demo.service.CompressionExperimentService;
import com.example.demo.vo.CompressionExperimentReportVO;
import com.example.demo.vo.CompressionExperimentVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/compression-experiments")
public class CompressionExperimentController {

    private final CompressionExperimentService compressionExperimentService;

    public CompressionExperimentController(CompressionExperimentService compressionExperimentService) {
        this.compressionExperimentService = compressionExperimentService;
    }

    @PostMapping
    public Result<CompressionExperimentVO> create(
            @Valid @RequestBody CreateCompressionExperimentRequest requestBody,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(compressionExperimentService.create(currentUserId, requestBody));
    }

    @GetMapping
    public Result<List<CompressionExperimentVO>> list(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "method", required = false) String method,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(compressionExperimentService.list(currentUserId, status, method));
    }

    @GetMapping("/{id}")
    public Result<CompressionExperimentVO> detail(@PathVariable("id") Long id,
                                                  HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(compressionExperimentService.detail(currentUserId, id));
    }

    @PutMapping("/{id}")
    public Result<CompressionExperimentVO> update(
            @PathVariable("id") Long id,
            @RequestBody UpdateCompressionExperimentRequest requestBody,
            HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(compressionExperimentService.update(currentUserId, id, requestBody));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id,
                               HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        compressionExperimentService.delete(currentUserId, id);

        return Result.success();
    }

    @PostMapping("/{id}/recalculate")
    public Result<CompressionExperimentVO> recalculate(@PathVariable("id") Long id,
                                                       HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(compressionExperimentService.recalculate(currentUserId, id));
    }

    @GetMapping("/{id}/report")
    public Result<CompressionExperimentReportVO> report(@PathVariable("id") Long id,
                                                        HttpServletRequest request) {

        Long currentUserId = (Long) request.getAttribute("currentUserId");

        return Result.success(compressionExperimentService.report(currentUserId, id));
    }
}
