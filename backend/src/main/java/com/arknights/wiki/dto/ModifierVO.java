package com.arknights.wiki.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 环境词条展示对象：词条 + 阶段效果。
 */
@Data
public class ModifierVO {

    private Long id;
    private Long themeId;
    private String themeName;
    /** UTOPIA / DYSTOPIA / SHISUI */
    private String kind;
    private String name;
    private String description;
    private Integer version;
    private LocalDateTime updateTime;

    /** 阶段效果，按 stageOrder 升序 */
    private List<StageVO> stages;

    @Data
    public static class StageVO {
        private Integer stageOrder;
        private String stageName;
        private String effect;
    }
}
