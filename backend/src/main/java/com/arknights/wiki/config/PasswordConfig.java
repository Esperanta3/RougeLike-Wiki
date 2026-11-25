package com.arknights.wiki.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码编码器。
 *
 * <p>BCrypt 自带随机盐，同一明文每次加密结果不同，明文不可逆；
 * 相比 MD5+固定盐，抗彩虹表与暴力破解能力强得多。</p>
 */
@Configuration
public class PasswordConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // strength=10：单次约 50-80ms，安全性与登录响应速度的平衡点
        return new BCryptPasswordEncoder(10);
    }
}
