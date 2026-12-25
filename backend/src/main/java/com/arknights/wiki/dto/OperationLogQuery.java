package com.arknights.wiki.dto;

import lombok.Data;

/**
 * 操作日志分页查询条件。
 */
@Data
public class OperationLogQuery {

    /** 关键词：匹配用户名、操作描述、模块类名或请求路径 */
    private String keyword;

    /** 1-成功 0-失败，空表示全部 */
    private Integer success;

    private long page = 1;

    private long size = 10;
}
