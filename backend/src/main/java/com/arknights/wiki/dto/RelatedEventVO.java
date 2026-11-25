package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 藏品详情页里的“相关事件”。
 */
@Data
public class RelatedEventVO {

    private Long eventId;
    private String eventName;
    private String eventType;
    private Integer floorMin;
    private Integer floorMax;
    private String acquireType;
}
