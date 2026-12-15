package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 词条阶段效果 is_modifier_stage，与 {@link IsModifier} 为 1:N。
 */
@Data
@TableName("is_modifier_stage")
public class IsModifierStage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long modifierId;

    /** 阶段顺序，从 1 开始 */
    private Integer stageOrder;

    /** 效果 / 早期·中期·晚期 / 朦胧·真切·入髓·醒觉 */
    private String stageName;

    private String effect;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
