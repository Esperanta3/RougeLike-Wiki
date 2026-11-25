package com.arknights.wiki.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册请求。
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "不能为空")
    @Size(min = 3, max = 20, message = "长度需在 3-20 个字符之间")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "只能包含字母、数字、下划线")
    private String username;

    @NotBlank(message = "不能为空")
    @Size(min = 6, max = 32, message = "长度需在 6-32 个字符之间")
    private String password;

    @Size(max = 20, message = "长度不能超过 20 个字符")
    private String nickname;

    @Email(message = "格式不正确")
    private String email;
}
