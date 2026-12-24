package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 历史版本展示对象。
 *
 * <p>快照本身仍以 JSON 字符串返回，前端用同一份字段映射做版本间 diff；
 * 这里额外补上操作人昵称，避免界面上只能看到用户 id。</p>
 */
@Data
public class RevisionVO {

    private Long id;
    private String targetType;
    private Long targetId;
    private Integer versionNo;
    private String snapshotJson;
    private String changeSummary;
    private Long editRequestId;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createTime;
}
