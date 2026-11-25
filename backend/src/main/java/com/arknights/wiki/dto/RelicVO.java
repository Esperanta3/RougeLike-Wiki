package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 藏品展示对象：主题名、稀有度中文、是否已收藏都提前算好，前端不做翻译。
 */
@Data
public class RelicVO {

    private Long id;
    private Long themeId;
    private String themeName;
    private String name;
    private String description;
    private String effect;
    private Integer rarity;
    /** 稀有度中文，如“超稀有” */
    private String rarityLabel;
    private String relicType;
    private String source;
    private String iconUrl;
    private Integer version;
    /** 当前登录用户是否已收藏；未登录恒为 false */
    private Boolean favorite;
    private LocalDateTime updateTime;
    /** 相关事件（详情页展示），列表查询时为空 */
    private List<RelatedEventVO> relatedEvents;
}
