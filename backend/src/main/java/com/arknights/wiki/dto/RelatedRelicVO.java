package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 事件详情页里的“掉落藏品”。
 */
@Data
public class RelatedRelicVO {

    private Long relicId;
    private String name;
    /** 稀有度档位 t0-t3，可能为空 */
    private String rarity;
    private String rarityLabel;
    private String relicType;
    /** DROP / BUY / REWARD */
    private String acquireType;
    private java.math.BigDecimal probability;
    private String conditionText;
}
