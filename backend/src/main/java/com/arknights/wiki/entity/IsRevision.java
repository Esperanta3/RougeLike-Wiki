package com.arknights.wiki.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 版本快照 is_revision：审核通过后写入，支持历史对比与回滚。
 *
 * <p>为什么不直接把历史塞进主表？主表只保留“当前版本”，
 * 历史读取频率低但要求不可篡改，拆表后主表更窄、查询更快。</p>
 */
@Data
@TableName("is_revision")
public class IsRevision {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** RELIC / EVENT / COIN / PART / MODIFIER */
    private String targetType;

    private Long targetId;

    /** 版本号，同一目标从 1 开始递增 */
    private Integer versionNo;

    /** 该版本记录的完整 JSON 快照 */
    private String snapshotJson;

    private String changeSummary;

    /** 来源申请单，便于追溯“这一版是谁改的” */
    private Long editRequestId;

    private Long operatorId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
