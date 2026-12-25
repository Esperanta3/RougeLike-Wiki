package com.arknights.wiki.controller;

import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.OperationLogDetailVO;
import com.arknights.wiki.dto.OperationLogQuery;
import com.arknights.wiki.dto.OperationLogVO;
import com.arknights.wiki.security.AdminOnly;
import com.arknights.wiki.service.OperationLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 操作日志接口：管理员分页查询，以及登录后的最近动态公告。
 */
@RestController
@RequestMapping("/operation-logs")
@RequiredArgsConstructor
public class OperationLogController {

    private final OperationLogService operationLogService;

    /**
     * 操作日志管理页（管理员）：支持关键词、成功状态与分页。
     */
    @AdminOnly
    @GetMapping
    public Result<PageResult<OperationLogDetailVO>> page(OperationLogQuery query) {
        return Result.ok(operationLogService.page(query));
    }

    @GetMapping("/recent")
    public Result<List<OperationLogVO>> recent(@RequestParam(defaultValue = "5") int limit) {
        return Result.ok(operationLogService.recent(limit));
    }
}
