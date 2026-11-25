package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 集成战略主题 is_theme（IS2 傀影与猩红孤钻、IS3 水月与深蓝之树 ……）。
 *
 * <p>主题是数据的第一层维度：同样的“第 3 层”在不同主题里含义完全不同，
 * 因此事件与藏品都必须挂在主题下。</p>
 */
@Data
@TableName("is_theme")
public class IsTheme {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 主题代号，如 IS2 */
    private String code;

    private String name;

    private String description;

    private String coverUrl;

    private Integer sortOrder;

    /** 1-开放 0-关闭 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
