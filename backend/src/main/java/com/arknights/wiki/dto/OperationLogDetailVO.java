package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志详情（管理员日志页使用）。
 */
@Data
public class OperationLogDetailVO {

    private Long id;
    private Long userId;
    private String username;
    private String module;
    private String operation;
    private String method;
    private String requestUri;
    private String requestParam;
    private String ip;
    private Long costMs;
    private Integer success;
    private String errorMsg;
    private LocalDateTime createTime;
}
