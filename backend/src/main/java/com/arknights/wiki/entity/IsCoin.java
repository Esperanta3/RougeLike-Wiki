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
 * 通宝 is_coin（岁的界园志异独有）。
 *
 * <p>与 {@link IsRelic} 并列挂在主题下，而不是合并成一张表：
 * 藏品的「类型」是品目（多元奇物/斗争之物），通宝的「类型」是五行属性（花/厉/衡/历），
 * 同名列承载两种语义，合并后查询与筛选都容易出错。</p>
 */
@Data
@TableName("is_coin")
public class IsCoin {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属主题 */
    private Long themeId;

    /** 通宝类别：花 / 厉 / 衡 */
    private String coinType;

    /** 通宝名称（不含「花-」这类前缀） */
    private String name;

    /** 稀有度档位 t0-t3 */
    private String rarity;

    /** 描述 */
    private String description;

    /** 效果：投出时 / 加入钱盒时 / 失去时 */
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
