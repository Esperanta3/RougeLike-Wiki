package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 事件-藏品关联表 event_relic，M:N 的中间表。
 *
 * <p>中间表不只是两个外键：还挂了“获取方式 / 概率 / 触发条件”这些只属于
 * 这对关系的属性，这正是 M:N 需要独立实体而不是简单嵌套的典型场景。</p>
 */
@Data
@TableName("event_relic")
public class EventRelic {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long eventId;

    private Long relicId;

    /** 获取方式：DROP-掉落 BUY-购买 REWARD-奖励 */
    private String acquireType;

    /** 掉落概率（百分比），可为空表示固定掉落 */
    private BigDecimal probability;

    /** 触发条件说明 */
    private String conditionText;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
