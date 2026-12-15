package com.agentrent.user.service;

import com.agentrent.common.BusinessException;
import com.agentrent.common.JwtUtil;
import com.agentrent.user.dto.LoginDto;
import com.agentrent.user.dto.RegisterDto;
import com.agentrent.user.dto.UpdateProfileDto;
import com.agentrent.user.entity.SysUser;
import com.agentrent.user.mapper.SysUserMapper;
import com.agentrent.user.vo.AuthVo;
import com.agentrent.user.vo.UserProfileVo;
import com.agentrent.wallet.entity.WalletAccount;
import com.agentrent.wallet.service.WalletService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 用户认证与账号服务
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final BigDecimal WELCOME_BONUS = new BigDecimal("500.00");

    private final SysUserMapper sysUserMapper;
    private final WalletService walletService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional(rollbackFor = Exception.class)
    public AuthVo register(RegisterDto dto) {
        Long count = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, dto.getUsername().trim()));
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername().trim());
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname().trim());
        user.setAvatarUrl("");
        user.setBio("AgentRent 平台认证创作者与体验官");
        user.setSkills("");
        user.setRole("USER");
        user.setStatus("ACTIVE");
        sysUserMapper.insert(user);

        walletService.initWelcomeWallet(user.getId(), WELCOME_BONUS);
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new AuthVo(token, toProfileVo(user));
    }

    public AuthVo login(LoginDto dto) {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, dto.getUsername().trim()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPasswordHash())) {
            throw new BusinessException("用户名或密码错误");
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new BusinessException(403, "账号已被停用");
        }
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new AuthVo(token, toProfileVo(user));
    }

    public UserProfileVo getProfile(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return toProfileVo(user);
    }

    @Transactional(rollbackFor = Exception.class)
    public UserProfileVo updateProfile(Long userId, UpdateProfileDto dto) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (dto.getNickname() != null) {
            user.setNickname(dto.getNickname().trim());
        }
        if (dto.getAvatarUrl() != null) {
            user.setAvatarUrl(dto.getAvatarUrl().trim());
        }
        if (dto.getBio() != null) {
            user.setBio(dto.getBio().trim());
        }
        if (dto.getSkills() != null) {
            user.setSkills(dto.getSkills().trim());
        }
        sysUserMapper.updateById(user);
        return toProfileVo(user);
    }

    private UserProfileVo toProfileVo(SysUser user) {
        WalletAccount wallet = walletService.getOrCreateWallet(user.getId());
        UserProfileVo vo = new UserProfileVo();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setBio(user.getBio());
        vo.setSkills(user.getSkills());
        vo.setRole(user.getRole());
        vo.setStatus(user.getStatus());
        vo.setCreatedAt(user.getCreatedAt());
        vo.setBalance(wallet.getBalance());
        vo.setFrozenBalance(wallet.getFrozenBalance());
        vo.setTotalEarned(wallet.getTotalEarned());
        return vo;
    }
}
