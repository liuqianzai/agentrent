package com.agentrent.user.controller;

import com.agentrent.common.Result;
import com.agentrent.common.UserContext;
import com.agentrent.user.dto.UpdateProfileDto;
import com.agentrent.user.service.AuthService;
import com.agentrent.user.service.UserService;
import com.agentrent.user.vo.SellerProfileVo;
import com.agentrent.user.vo.UserProfileVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 用户资料与开发者主页接口
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final AuthService authService;
    private final UserService userService;

    @PutMapping("/profile")
    public Result<UserProfileVo> updateProfile(@RequestBody UpdateProfileDto dto) {
        return Result.ok(authService.updateProfile(UserContext.requireUserId(), dto));
    }

    @GetMapping("/{userId}/seller-profile")
    public Result<SellerProfileVo> sellerProfile(@PathVariable Long userId) {
        return Result.ok(userService.getSellerProfile(userId));
    }
}
