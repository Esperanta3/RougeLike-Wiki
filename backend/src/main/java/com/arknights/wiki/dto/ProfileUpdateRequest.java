package com.arknights.wiki.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 个人资料修改。
 */
@Data
public class ProfileUpdateRequest {

    @Size(max = 20, message = "长度不能超过 20 个字符")
    private String nickname;

    @Email(message = "格式不正确")
    private String email;

    @Size(max = 200, message = "长度不能超过 200 个字符")
    private String bio;

    private String avatar;
}
