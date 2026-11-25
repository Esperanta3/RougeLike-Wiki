package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户收藏 is_favorite，user ↔ relic 的 M:N。
 */
@Data
@TableName("is_favorite")
public class IsFavorite {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long relicId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
