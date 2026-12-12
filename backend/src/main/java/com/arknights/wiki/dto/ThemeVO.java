package com.arknights.wiki.dto;

import lombok.Data;

import java.util.List;

/**
 * 主题展示对象：主题本身 + 它拥有的模块。
 */
@Data
public class ThemeVO {

    private Long id;
    private String code;
    private String name;
    private String description;
    private String coverUrl;
    private Integer sortOrder;

    /** 按 sortOrder 排序的模块列表 */
    private List<ThemeModuleVO> modules;
}
