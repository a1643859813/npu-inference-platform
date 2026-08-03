package com.example.demo.controller;


import com.example.demo.common.Result;
import com.example.demo.dto.UserCreateRequest;
import com.example.demo.dto.UserUpdateRequest;
import com.example.demo.entity.User;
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
        public Result<List<User>> getAllUsers() {
            return Result.success(userService.getAllUsers());
        }
        @GetMapping("/{id}")
        public Result<User> getUserById(@PathVariable("id") Long id) {
            return Result.success(userService.getUserById(id));
        }
        @PostMapping
        public Result<User> createUser(@Valid@RequestBody UserCreateRequest request) {
            return Result.success(userService.createUser(request));
        }
        @PutMapping("/{id}")
        public Result<User> updateUser(
                @PathVariable("id") Long id,
                @Valid @RequestBody UserUpdateRequest request) {

            return Result.success(userService.updateUser(id, request));
        }
        @GetMapping("/search")
        public Result<List<User>> searchUsers(
                @RequestParam(value = "name", required = false) String name,
                @RequestParam(value = "role", required = false) String role) {

            return Result.success(userService.searchUsers(name, role));
        }
        @GetMapping("/page")
        public Result<Page<User>> pageUsers(
                @RequestParam(value = "pageNum", required = false, defaultValue = "1") Long pageNum,
                @RequestParam(value = "pageSize", required = false, defaultValue = "10") Long pageSize) {

            return Result.success(userService.pageUsers(pageNum, pageSize));
        }
        @DeleteMapping("/{id}")
        public Result<Void> deleteUserById(@PathVariable("id") Long id){
            userService.deleteUserById(id);
            return Result.success();
        }
    }



