package com.zzy.campustrade.controller;

import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.dto.LoginRequest;
import com.zzy.campustrade.dto.RegisterRequest;
import com.zzy.campustrade.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ApiResult<Map<String, Object>> register(@Valid @RequestBody RegisterRequest req) {
        return ApiResult.ok(userService.register(req));
    }

    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return ApiResult.ok(userService.login(req));
    }
}
