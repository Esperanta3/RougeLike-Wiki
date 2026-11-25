package com.arknights.wiki.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录响应：token + 用户信息，前端一次拿到，避免二次请求。
 */
@Data
@AllArgsConstructor
public class LoginResponse {

    private String token;

    /** token 有效期（分钟） */
    private long expiresIn;

    private UserVO user;
}
