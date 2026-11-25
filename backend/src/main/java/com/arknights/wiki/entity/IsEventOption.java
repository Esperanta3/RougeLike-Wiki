package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事件选项 is_event_option，与 {@link IsEvent} 为 1:N。
 */
@Data
@TableName("is_event_option")
public class IsEventOption {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    /** 选项展示顺序，从 1 开始 */
    private Integer optionOrder;

    /** 选项文本 */
    private String content;

    /** 选择后的结果描述 */
    private String resultText;

    /** 前置条件，如“需要藏品·X”“职业包含先锋” */
    private String requirement;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
