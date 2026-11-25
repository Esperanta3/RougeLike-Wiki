package com.arknights.wiki.controller;

import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.ProfileUpdateRequest;
import com.arknights.wiki.dto.UserVO;
import com.arknights.wiki.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人中心接口。
 */
@RestController
@RequestMapping("/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final AuthService authService;

    @GetMapping
    public Result<UserVO> profile() {
        return Result.ok(authService.currentUser());
    }

    @PutMapping
    public Result<UserVO> update(@Valid @RequestBody ProfileUpdateRequest request) {
        return Result.ok("已保存", authService.updateProfile(
                request.getNickname(), request.getEmail(), request.getBio(), request.getAvatar()));
    }
}
