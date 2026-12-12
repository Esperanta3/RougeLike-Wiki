package com.arknights.wiki.dto;

import com.arknights.wiki.entity.IsEventOption;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 事件详情：事件 + 全部选项 + 掉落藏品，一次请求拿全，避免前端瀑布式请求。
 */
@Data
public class EventDetailVO {

    private Long id;
    private Long themeId;
    private String themeName;
    private String name;
    private String eventType;
    private String description;
    private Integer floorMin;
    private Integer floorMax;
    /** 能否重复出现 1-能 0-否 null-未标注 */
    private Integer repeatable;
    private String imageUrl;
    private Integer version;
    private LocalDateTime updateTime;

    /** 选项列表，按 optionOrder 升序 */
    private List<IsEventOption> options;

    /** 该事件可能获得的藏品 */
    private List<RelatedRelicVO> relics;
}
