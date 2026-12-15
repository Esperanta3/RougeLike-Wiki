package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 环境词条查询条件。
 */
@Data
public class ModifierQuery {

    private Long themeId;

    /** UTOPIA / DYSTOPIA / SHISUI */
    private String kind;

    /** 关键词，匹配名称、描述 */
    private String keyword;

    private long page = 1;

    private long size = 12;
}
