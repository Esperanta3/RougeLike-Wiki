package com.arknights.wiki.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审核请求。
 */
@Data
public class ReviewRequest {

    /** true-通过 false-驳回 */
    private boolean approved;

    /** 审核意见，驳回时建议必填 */
    @Size(max = 200, message = "长度不能超过 200 个字符")
    private String comment;
}
