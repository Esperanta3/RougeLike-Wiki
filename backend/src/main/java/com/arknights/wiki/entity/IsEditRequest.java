package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户修改申请 is_edit_request，与 {@link SysUser} 为 1:N。
 *
 * <p>设计要点：</p>
 * <ol>
 *   <li><b>多态目标</b>：target_type + target_id 指向藏品、事件、通宝/零件或环境词条。因为目标跨多张表，
 *       这里无法建真外键，改用 (target_type, target_id) 联合索引 + 应用层校验。</li>
 *   <li><b>快照式存储</b>：before_json / after_json 存整条记录的 JSON，
 *       前端可据此渲染红绿 diff，也比“字段名+旧值+新值”三张表省事得多。</li>
 *   <li>before_json 由服务端在提交时读取当前记录生成，不接受前端传入，避免伪造。</li>
 * </ol>
 */
@Data
@TableName("is_edit_request")
public class IsEditRequest {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 提交人 */
    private Long userId;

    /** RELIC / EVENT / COIN / PART / MODIFIER */
    private String targetType;

    /** 目标记录 id；新增类申请为 null */
    private Long targetId;

    /** 冗余目标名称，列表页免去关联查询 */
    private String targetName;

    /** CREATE / UPDATE / DELETE */
    private String action;

    private String beforeJson;

    private String afterJson;

    /** 申请人填写的修改理由 */
    private String reason;

    /** PENDING / APPROVED / REJECTED */
    private String status;

    private Long reviewerId;

    private String reviewComment;

    private LocalDateTime reviewTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
