package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.LoginRequest;
import com.arknights.wiki.dto.LoginResponse;
import com.arknights.wiki.dto.RegisterRequest;
import com.arknights.wiki.dto.UserVO;
import com.arknights.wiki.entity.SysUser;
import com.arknights.wiki.entity.UserProfile;
import com.arknights.wiki.mapper.SysUserMapper;
import com.arknights.wiki.mapper.UserProfileMapper;
import com.arknights.wiki.security.JwtUtil;
import com.arknights.wiki.security.LoginUser;
import com.arknights.wiki.security.UserContext;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 认证与用户资料服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final UserProfileMapper profileMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 注册：建账号 + 建 1:1 的扩展资料，两步在同一事务里。
     */
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(RegisterRequest request) {
        Long count = userMapper.selectCount(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, request.getUsername()));
        if (count != null && count > 0) {
            throw new BizException("用户名已被占用");
        }

        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(StringUtils.hasText(request.getNickname()) ? request.getNickname() : request.getUsername());
        user.setEmail(request.getEmail());
        user.setRole(WikiDict.ROLE_USER);
        user.setStatus(1);
        userMapper.insert(user);

        UserProfile profile = new UserProfile();
        profile.setUserId(user.getId());
        profile.setContributionScore(0);
        profile.setTitle(WikiDict.titleOf(0));
        profile.setApprovedCount(0);
        profile.setRejectedCount(0);
        profileMapper.insert(profile);

        log.info("新用户注册: id={}, username={}", user.getId(), user.getUsername());
        return toVO(user, profile);
    }

    /**
     * 登录：校验密码后签发 JWT。
     */
    public LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, request.getUsername()));
        // 账号不存在与密码错误返回同一句提示，避免被用来枚举用户名
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException("账号已被禁用，请联系管理员");
        }

        UserProfile profile = profileMapper.selectOne(
                Wrappers.<UserProfile>lambdaQuery().eq(UserProfile::getUserId, user.getId()));
        if (profile != null) {
            profile.setLastLoginTime(LocalDateTime.now());
            profileMapper.updateById(profile);
        }

        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRole());
        String token = jwtUtil.generate(loginUser);
        return new LoginResponse(token, jwtUtil.getExpireMinutes(), toVO(user, profile));
    }

    /**
     * 当前登录用户信息。
     */
    public UserVO currentUser() {
        Long userId = UserContext.require().getId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        UserProfile profile = profileMapper.selectOne(
                Wrappers.<UserProfile>lambdaQuery().eq(UserProfile::getUserId, userId));
        return toVO(user, profile);
    }

    /**
     * 修改自己的资料（昵称/邮箱/简介/头像）。
     */
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateProfile(String nickname, String email, String bio, String avatar) {
        Long userId = UserContext.require().getId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (StringUtils.hasText(nickname)) {
            user.setNickname(nickname);
        }
        if (email != null) {
            user.setEmail(email);
        }
        userMapper.updateById(user);

        UserProfile profile = profileMapper.selectOne(
                Wrappers.<UserProfile>lambdaQuery().eq(UserProfile::getUserId, userId));
        if (profile == null) {
            profile = new UserProfile();
            profile.setUserId(userId);
            profile.setContributionScore(0);
            profile.setTitle(WikiDict.titleOf(0));
            profile.setApprovedCount(0);
            profile.setRejectedCount(0);
            profileMapper.insert(profile);
        }
        if (bio != null) {
            profile.setBio(bio);
        }
        if (avatar != null) {
            profile.setAvatar(avatar);
        }
        profileMapper.updateById(profile);
        return toVO(user, profile);
    }

    /**
     * 实体 → VO。password 字段不会出现在 VO 上，天然避免泄露。
     */
    private UserVO toVO(SysUser user, UserProfile profile) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setRole(user.getRole());
        vo.setContributionScore(profile == null ? 0 : profile.getContributionScore());
        vo.setTitle(profile == null ? WikiDict.titleOf(0) : profile.getTitle());
        vo.setApprovedCount(profile == null ? 0 : profile.getApprovedCount());
        vo.setRejectedCount(profile == null ? 0 : profile.getRejectedCount());
        if (profile != null) {
            vo.setAvatar(profile.getAvatar());
            vo.setBio(profile.getBio());
            vo.setLastLoginTime(profile.getLastLoginTime());
        }
        return vo;
    }
}
