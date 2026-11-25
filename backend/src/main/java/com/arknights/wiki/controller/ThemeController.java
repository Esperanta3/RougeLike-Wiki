package com.arknights.wiki.controller;

import com.arknights.wiki.common.Result;
import com.arknights.wiki.entity.IsTheme;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.ThemeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 主题接口（供导航栏使用，数据量小无需分页）。
 */
@RestController
@RequestMapping("/themes")
@RequiredArgsConstructor
public class ThemeController {

    private final ThemeService themeService;

    @PublicApi
    @GetMapping
    public Result<List<IsTheme>> list() {
        return Result.ok(themeService.listAll());
    }
}
