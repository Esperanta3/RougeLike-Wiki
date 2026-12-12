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
    /** 藏品编号 */
    private String code;
    private String name;
    private String description;
    private String effect;
    /** 稀有度档位 t0-t3，可能为空 */
    private String rarity;
    /** 稀有度展示文本，缺失时为「待补充」 */
    private String rarityLabel;
    private String relicType;
    /** 行商售价 */
    private Integer price;
    /** 易与价格 */
    private Integer tradePrice;
    /** 失与得可否交换 1-可 0-不可 null-未标注 */
    private Integer tradeable;
    private String remark;
    private String source;
    private String iconUrl;
    private Integer version;
    /** 当前登录用户是否已收藏；未登录恒为 false */
    private Boolean favorite;
    private LocalDateTime updateTime;
    /** 相关事件（详情页展示），列表查询时为空 */
    private List<RelatedEventVO> relatedEvents;
}
