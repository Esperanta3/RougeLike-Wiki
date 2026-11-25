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

    private String name;

    /** 藏品描述 */
    private String description;

    /** 效果文本 */
    private String effect;

    /** 稀有度：1-普通 2-稀有 3-超稀有 */
    private Integer rarity;

    /** 类型：职业 / 战术 / 结局 / 特殊 / 消耗品 */
    private String relicType;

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
