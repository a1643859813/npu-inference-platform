package com.example.demo.controller;


import com.example.demo.audit.AuditLog;
import com.example.demo.common.Result;
import com.example.demo.dto.UpdateUserRoleRequest;
import com.example.demo.dto.UserCreateRequest;
import com.example.demo.dto.UserUpdateRequest;
import com.example.demo.entity.User;
import com.example.demo.security.RequireRole;
import com.example.demo.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

    @RestController
    @RequestMapping("/users")
    public class UserController {
        private final UserService userService;
        public UserController(UserService userService)
        {
            this.userService = userService;
        }
        @GetMapping
        @RequireRole({"ADMIN", "OPS"})
        public Result<List<User>> getAllUsers() {
            return Result.success(userService.getAllUsers());
        }
        @GetMapping("/{id}")
        @RequireRole({"ADMIN", "OPS"})
        public Result<User> getUserById(@PathVariable("id") Long id) {
            return Result.success(userService.getUserById(id));
        }
        @PostMapping
        @RequireRole({"ADMIN"})
        @AuditLog(module = "USER_RBAC", action = "CREATE_USER")
        public Result<User> createUser(@Valid@RequestBody UserCreateRequest request) {
            return Result.success(userService.createUser(request));
        }
        @PutMapping("/{id}")
        @RequireRole({"ADMIN"})
        @AuditLog(module = "USER_RBAC", action = "UPDATE_USER")
        public Result<User> updateUser(
                @PathVariable("id") Long id,
                @Valid @RequestBody UserUpdateRequest request) {

            return Result.success(userService.updateUser(id, request));
        }
        @PutMapping("/{id}/role")
        @RequireRole({"ADMIN"})
        @AuditLog(module = "USER_RBAC", action = "UPDATE_ROLE")
        public Result<User> updateUserRole(
                @PathVariable("id") Long id,
                @Valid @RequestBody UpdateUserRoleRequest request) {

            return Result.success(userService.updateUserRole(id, request.getRole()));
        }
        @GetMapping("/search")
        @RequireRole({"ADMIN", "OPS"})
        public Result<List<User>> searchUsers(
                @RequestParam(value = "name", required = false) String name,
                @RequestParam(value = "role", required = false) String role) {

            return Result.success(userService.searchUsers(name, role));
        }
        @GetMapping("/page")
        @RequireRole({"ADMIN", "OPS"})
        public Result<Page<User>> pageUsers(
                @RequestParam(value = "pageNum", required = false, defaultValue = "1") Long pageNum,
                @RequestParam(value = "pageSize", required = false, defaultValue = "10") Long pageSize) {

            return Result.success(userService.pageUsers(pageNum, pageSize));
        }
        @DeleteMapping("/{id}")
        @RequireRole({"ADMIN"})
        @AuditLog(module = "USER_RBAC", action = "DELETE_USER")
        public Result<Void> deleteUserById(@PathVariable("id") Long id){
            userService.deleteUserById(id);
            return Result.success();
        }
    }



