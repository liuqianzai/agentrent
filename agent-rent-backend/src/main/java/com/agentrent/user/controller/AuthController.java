package com.agentrent.user.controller;

import com.agentrent.common.Result;
import com.agentrent.common.UserContext;
import com.agentrent.user.dto.LoginDto;
import com.agentrent.user.dto.RegisterDto;
import com.agentrent.user.service.AuthService;
import com.agentrent.user.vo.AuthVo;
import com.agentrent.user.vo.UserProfileVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录认证控制器
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public Result<AuthVo> register(@Valid @RequestBody RegisterDto dto) {
        return Result.ok(authService.register(dto));
    }

    @PostMapping("/login")
    public Result<AuthVo> login(@Valid @RequestBody LoginDto dto) {
        return Result.ok(authService.login(dto));
    }

    @GetMapping("/me")
    public Result<UserProfileVo> me() {
        return Result.ok(authService.getProfile(UserContext.requireUserId()));
    }
}
