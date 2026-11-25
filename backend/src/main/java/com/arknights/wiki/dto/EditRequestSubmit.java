package com.arknights.wiki.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

/**
 * 提交修改申请。
 *
 * <p>注意：这里<b>只接收修改后的内容</b>。修改前的快照由服务端现场读取生成，
 * 若接受前端传入 before，用户就能伪造“原内容”来掩盖自己的改动。</p>
 */
@Data
public class EditRequestSubmit {

    /** RELIC / EVENT */
    @NotBlank(message = "不能为空")
    private String targetType;

    /** UPDATE / DELETE 必填；CREATE 传空 */
    private Long targetId;

    /** CREATE / UPDATE / DELETE */
    @NotBlank(message = "不能为空")
    private String action;

    /** 修改后的字段集合，如 {"name":"xxx","description":"yyy"} */
    @NotNull(message = "不能为空")
    private Map<String, Object> after;

    /** 修改理由，审核员判断依据 */
    private String reason;
}
