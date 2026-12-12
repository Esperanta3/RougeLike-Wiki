package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通宝展示对象。
 */
@Data
public class CoinVO {

    private Long id;
    private Long themeId;
    private String themeName;
    /** 花 / 厉 / 衡 / 历 */
    private String coinType;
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
