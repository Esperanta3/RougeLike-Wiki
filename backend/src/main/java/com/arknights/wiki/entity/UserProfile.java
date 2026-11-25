package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户扩展信息 user_profile，与 {@link SysUser} 为 1:1。
 */
@Data
@TableName("user_profile")
public class UserProfile {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联 sys_user.id，唯一索引保证 1:1 */
    private Long userId;

    private String avatar;

    private String bio;

    /** 贡献分：审核通过的申请按条累加 */
    private Integer contributionScore;

    /** 头衔，由贡献分换算 */
    private String title;

    private Integer approvedCount;

    private Integer rejectedCount;

    private LocalDateTime lastLoginTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
