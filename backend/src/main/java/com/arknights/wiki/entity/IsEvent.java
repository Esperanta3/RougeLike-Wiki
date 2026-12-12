package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事件节点 is_event。
 */
@Data
@TableName("is_event")
public class IsEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属主题 */
    private Long themeId;

    private String name;

    /** 作战 / 不期而遇 / 安全屋 / 诡意行商 / 命运所指 */
    private String eventType;

    /** 剧情描述 */
    private String description;

    /** 出现层数下限 */
    private Integer floorMin;

    /** 出现层数上限，与下限相同表示固定层 */
    private Integer floorMax;

    /** 能否重复出现 1-能 0-否 null-未标注 */
    private Integer repeatable;

    private String imageUrl;

    /** 1-已发布 0-草稿 */
    private Integer status;

    @Version
    private Integer version;

    private Long createBy;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
