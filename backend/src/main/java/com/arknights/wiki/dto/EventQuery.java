package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 事件列表查询条件。
 */
@Data
public class EventQuery {

    private Long themeId;

    /** 事件类型 */
    private String eventType;

    /** 指定层数，返回该层可能出现的事件 */
    private Integer floor;

    private String keyword;

    private long page = 1;

    private long size = 10;
}
