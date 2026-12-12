package com.arknights.wiki.controller;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.ThemeVO;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.ThemeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 主题接口。首页用列表（含模块与条目数），主题页用详情。
 */
@RestController
@RequestMapping("/themes")
@RequiredArgsConstructor
public class ThemeController {

    private final ThemeService themeService;

    @PublicApi
    @GetMapping
    public Result<List<ThemeVO>> list() {
        return Result.ok(themeService.listWithModules());
    }

    @PublicApi
    @GetMapping("/{id}")
    public Result<ThemeVO> detail(@PathVariable Long id) {
        ThemeVO theme = themeService.detail(id);
        if (theme == null) {
            throw BizException.notFound("主题不存在");
        }
        return Result.ok(theme);
    }
}
