package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 藏品池查询条件（对应“藏品池”页面的筛选栏）。
 */
@Data
public class RelicQuery {

    /** 主题，为空表示全部主题 */
    private Long themeId;

    /**
     * 稀有度档位 t0-t3。
     * 传 "NONE" 表示筛选「未标注」的那部分（界园藏品整列未标注）。
     */
    private String rarity;

    /** 类型：多元奇物 / 斗争之物 / 巧用珍藏 …… */
    private String relicType;

    /** 关键词，同时匹配名称、描述、效果 */
    private String keyword;

    /** 仅看已收藏 */
    private Boolean onlyFavorite;

    private long page = 1;

    private long size = 12;
}
