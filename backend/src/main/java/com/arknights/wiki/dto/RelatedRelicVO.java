package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 事件详情页里的“掉落藏品”。
 */
@Data
public class RelatedRelicVO {

    private Long relicId;
    private String name;
    private Integer rarity;
    private String rarityLabel;
    private String relicType;
    /** DROP / BUY / REWARD */
    private String acquireType;
    private java.math.BigDecimal probability;
    private String conditionText;
}
