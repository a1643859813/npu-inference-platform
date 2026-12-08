package com.example.demo.controller;

import com.example.demo.common.Result;
import com.example.demo.exception.BusinessException;
import com.example.demo.storage.MinioStorageService;
import com.example.demo.storage.StoredObjectVO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Paths;
import java.util.Map;

/**
 * MinIO / S3 object storage endpoints.
 */
@RestController
@RequestMapping("/storage")
public class StorageController {

    private final MinioStorageService minioStorageService;

    public StorageController(MinioStorageService minioStorageService) {
        this.minioStorageService = minioStorageService;
    }

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        return Result.success(minioStorageService.healthCheck());
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<StoredObjectVO> upload(@RequestParam("file") MultipartFile file,
                                         HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("currentUserId");
        if (userId == null || userId <= 0) {
            throw new BusinessException("用户未登录");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        try {
            byte[] bytes = file.getBytes();
            String sha256 = MinioStorageService.sha256Hex(bytes);
            String origName = file.getOriginalFilename();
            String safeName = (origName == null || origName.isBlank())
                    ? "upload.bin"
                    : Paths.get(origName).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
            String objectKey = "uploads/user-" + userId + "/" + sha256 + "_" + safeName;
            return Result.success(minioStorageService.uploadBytes(objectKey, bytes, file.getContentType()));
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文件上传失败：" + e.getMessage());
        }
    }

    @GetMapping("/presign")
    public Result<String> presign(@RequestParam("objectKey") String objectKey,
                                  @RequestParam(value = "expirySeconds", required = false, defaultValue = "3600") int expirySeconds) {
        return Result.success(minioStorageService.getPresignedUrl(objectKey, expirySeconds));
    }
}
