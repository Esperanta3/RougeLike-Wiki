package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通宝 / 零件展示对象。
 */
@Data
public class TokenVO {

    private Long id;
    private Long themeId;
    private String themeName;
    /** COIN / PART */
    private String kind;
    /** 花 / 厉 / 衡 或 自然物 / 加工品 / 概念体 */
    private String category;
    private String name;
    /** 稀有度档位 t0-t3，可能为空 */
    private String rarity;
    /** 缺失时为「待补充」 */
    private String rarityLabel;
    private String description;
    private String effect;
    private Integer version;
    private LocalDateTime updateTime;
}
