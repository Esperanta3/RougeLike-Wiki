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
 * 通宝 / 零件 is_token。
 *
 * <p>两者字段完全同构（类别、名称、稀有度、描述、效果），只是类别词表不同：
 * 通宝是「花/厉/衡」，零件是「自然物/加工品/概念体」。
 * 因此共用一张表，用 {@code kind} 区分，避免两张一模一样的表各写一套 CRUD。</p>
 *
 * <p>与 {@link IsRelic} 分开，是因为藏品有编号、行商价格、易与价格、能否交换等
 * 专属字段，且其「类型」是品目，与这里的类别语义不同。</p>
 */
@Data
@TableName("is_token")
public class IsToken {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属主题 */
    private Long themeId;

    /** COIN-通宝 PART-零件 */
    private String kind;

    /** 类别：通宝 花/厉/衡；零件 自然物/加工品/概念体 */
    private String category;

    /** 名称（通宝不含「花-」这类前缀） */
    private String name;

    /** 稀有度档位 t0-t3 */
    private String rarity;

    private String description;

    private String effect;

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
