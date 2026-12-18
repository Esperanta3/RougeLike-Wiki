package com.arknights.wiki.controller;

import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.OperationLogVO;
import com.arknights.wiki.service.OperationLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员操作动态接口（登录后可访问）。
 */
@RestController
@RequestMapping("/operation-logs")
@RequiredArgsConstructor
public class OperationLogController {

    private final OperationLogService operationLogService;

    @GetMapping("/recent")
    public Result<List<OperationLogVO>> recent(@RequestParam(defaultValue = "5") int limit) {
        return Result.ok(operationLogService.recent(limit));
    }
}
