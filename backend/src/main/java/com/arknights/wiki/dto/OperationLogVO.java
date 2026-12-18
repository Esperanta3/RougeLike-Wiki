package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员操作动态（登录后公告窗口用）。
 */
@Data
public class OperationLogVO {

    private Long id;

    private String username;

    /** 操作描述，如「修改藏品」「审核修改申请」 */
    private String operation;

    /** 模块类名，如 RelicController */
    private String module;

    private LocalDateTime createTime;
}
