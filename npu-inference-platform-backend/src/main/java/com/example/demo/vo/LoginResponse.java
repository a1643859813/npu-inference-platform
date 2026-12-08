package com.example.demo.vo;

public class LoginResponse {
    private String token;

    private String refreshToken;

    private Long userId;

    private String name;

    private String role;

    public LoginResponse(String token, Long userId, String name) {
        this(token, null, userId, name, "USER");
    }

    public LoginResponse(String token, Long userId, String name, String role) {
        this(token, null, userId, name, role);
    }

    public LoginResponse(String token, String refreshToken, Long userId, String name, String role) {
        this.token = token;
        this.refreshToken = refreshToken;
        this.userId = userId;
        this.name = name;
        this.role = role;
    }

    public String getToken() {
        return token;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public Long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getRole() {
        return role;
    }
}
