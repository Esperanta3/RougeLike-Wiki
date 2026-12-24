package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 主题模块 is_theme_module，与 {@link IsTheme} 为 1:N。
 *
 * <p>每个主题拥有的模块不同（界园：收藏品/事件/通宝/岁时；黑流：收藏品/事件/零件/乌托邦/实托邦），
 * 做成数据后，新增主题只需要插几行，不用改代码。</p>
 */
@Data
@TableName("is_theme_module")
public class IsThemeModule {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long themeId;

    /** RELIC / EVENT / COIN / PART / UTOPIA / DYSTOPIA / SHISUI */
    private String moduleCode;

    /** 展示名称，如「收藏品」「乌托邦」 */
    private String moduleName;

    private Integer sortOrder;

    /** 1-已接入 0-待接入 */
    private Integer enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
