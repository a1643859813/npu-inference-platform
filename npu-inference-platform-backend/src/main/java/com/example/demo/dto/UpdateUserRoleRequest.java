package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "管理员更新用户角色请求")
public class UpdateUserRoleRequest {

    @Schema(description = "目标角色：ADMIN / OPS / USER", example = "OPS", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "角色不能为空")
    @Size(max = 32, message = "角色长度不能超过 32 个字符")
    private String role;

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
