package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 通宝池查询条件。
 */
@Data
public class CoinQuery {

    private Long themeId;

    /** 通宝类别：花 / 厉 / 衡 / 历 */
    private String coinType;

    /** 稀有度档位 t0-t3；传 NONE 表示只看未标注 */
    private String rarity;

    /** 关键词，同时匹配名称、描述、效果 */
    private String keyword;

    private long page = 1;

    private long size = 12;
}
