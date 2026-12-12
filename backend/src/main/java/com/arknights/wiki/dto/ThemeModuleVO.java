package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 主题页签：某个主题下的一个模块。
 */
@Data
public class ThemeModuleVO {

    /** RELIC / EVENT / COIN / PART / UTOPIA / DYSTOPIA / SHISUI */
    private String code;

    private String name;

    private Integer sortOrder;

    /** 该模块的数据是否已接入 */
    private Boolean enabled;

    /** 已接入模块的条目数；未接入为 null */
    private Long count;
}
