package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 通宝 / 零件查询条件。
 */
@Data
public class TokenQuery {

    /** COIN-通宝 PART-零件；为空表示两类都查 */
    private String kind;

    private Long themeId;

    /** 类别：通宝 花/厉/衡；零件 自然物/加工品/概念体 */
    private String category;

    /** 稀有度档位 t0-t3；传 NONE 表示只看未标注 */
    private String rarity;

    /** 关键词，同时匹配名称、描述、效果 */
    private String keyword;

    private long page = 1;

    private long size = 12;
}
