package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户展示对象：合并 sys_user 与 user_profile，绝不包含 password 字段。
 */
@Data
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String email;
    private String role;
    private String avatar;
    private String bio;
    /** 头衔 */
    private String title;
    /** 贡献分 */
    private Integer contributionScore;
    private Integer approvedCount;
    private Integer rejectedCount;
    private LocalDateTime lastLoginTime;
}
