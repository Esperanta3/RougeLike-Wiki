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
 * 藏品 is_relic。
 */
@Data
@TableName("is_relic")
public class IsRelic {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属主题 */
    private Long themeId;

    /** 藏品编号（各主题格式不同，如 001 / 1） */
    private String code;

    private String name;

    /** 藏品描述（界园数据源暂无此列，允许为空） */
    private String description;

    /** 效果文本 */
    private String effect;

    /** 稀有度档位 t0-t3；数据源未标注时为空 */
    private String rarity;

    /** 藏品类目，如 多元奇物 / 斗争之物 / 巧用珍藏 */
    private String relicType;

    /** 行商售价（黑流「价值」/ 界园「诡异行商价值」） */
    private Integer price;

    /** 易与价格（界园「易与价值」，多数未标注） */
    private Integer tradePrice;

    /** 失与得可否交换 1-可 0-不可 null-未标注 */
    private Integer tradeable;

    /** 备注栏原文 */
    private String remark;

    /** 出处，如“事件·不期而遇”“诡意行商” */
    private String source;

    private String iconUrl;

    /** 1-已发布 0-草稿 */
    private Integer status;

    /**
     * 乐观锁版本号：审核落库时必须带上当前版本，
     * 版本不匹配说明有人抢先改过，返回 409 让用户重新提交。
     */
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
