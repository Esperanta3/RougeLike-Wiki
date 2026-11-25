package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 申请单展示对象。
 */
@Data
public class EditRequestVO {

    private Long id;
    private Long userId;
    /** 提交人昵称，列表页直接展示 */
    private String userNickname;
    private String targetType;
    private Long targetId;
    private String targetName;
    private String action;
    private String reason;
    private String status;
    private String beforeJson;
    private String afterJson;
    private Long reviewerId;
    private String reviewerName;
    private String reviewComment;
    private LocalDateTime reviewTime;
    private LocalDateTime createTime;
}
