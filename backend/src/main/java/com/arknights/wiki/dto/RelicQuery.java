package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 藏品池查询条件（对应“藏品池”页面的筛选栏）。
 */
@Data
public class RelicQuery {

    /** 主题，为空表示全部主题 */
    private Long themeId;

    /** 稀有度 1/2/3 */
    private Integer rarity;

    /** 类型：职业/战术/结局/特殊/消耗品 */
    private String relicType;

    /** 关键词，同时匹配名称、描述、效果 */
    private String keyword;

    /** 仅看已收藏 */
    private Boolean onlyFavorite;

    private long page = 1;

    private long size = 12;
}
