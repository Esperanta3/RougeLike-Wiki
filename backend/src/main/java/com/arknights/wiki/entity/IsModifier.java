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
import java.util.List;

/**
 * 主题环境词条 is_modifier（乌托邦 / 实托邦 / 岁时）。
 *
 * <p>三类的阶段数不同：乌托邦只有 1 个「效果」，实托邦有早期/中期/晚期，
 * 岁时有朦胧/真切/入髓/醒觉。统一用子表 {@link IsModifierStage} 承载阶段效果。</p>
 */
@Data
@TableName("is_modifier")
public class IsModifier {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属主题 */
    private Long themeId;

    /** UTOPIA-乌托邦 DYSTOPIA-实托邦 SHISUI-岁时 */
    private String kind;

    private String name;

    private String description;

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

    /** 阶段效果，非数据库字段，仅在接口出入参中携带 */
    @TableField(exist = false)
    private List<IsModifierStage> stages;
}
