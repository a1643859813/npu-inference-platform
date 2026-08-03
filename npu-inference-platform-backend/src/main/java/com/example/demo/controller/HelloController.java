package com.example.demo.controller;

import com.example.demo.dto.UserCreateRequest;
import com.example.demo.entity.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello() {
        return "Hello Spring Boot";
    }

    @GetMapping("/welcome")
    public String welcome() {
        return "Welcome to Spring Boot";
    }

    @GetMapping("/hello/name/en")
    public String helloName(@RequestParam String name) {
        return "Hello " + name;
    }

    @GetMapping("/hello/name/zh")
    public String helloName2(@RequestParam String name) {
        return "Hello, " + name;
    }
}
