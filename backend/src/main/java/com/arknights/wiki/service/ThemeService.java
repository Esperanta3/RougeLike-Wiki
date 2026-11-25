package com.arknights.wiki.service;

import com.arknights.wiki.entity.IsTheme;
import com.arknights.wiki.mapper.IsThemeMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 主题服务：数据量小，直接全量查询并缓存到请求内。
 */
@Service
@RequiredArgsConstructor
public class ThemeService {

    private final IsThemeMapper themeMapper;

    /**
     * 全部开放中的主题，按 sortOrder 升序。
     */
    public List<IsTheme> listAll() {
        return themeMapper.selectList(Wrappers.<IsTheme>lambdaQuery()
                .eq(IsTheme::getStatus, 1)
                .orderByAsc(IsTheme::getSortOrder)
                .orderByAsc(IsTheme::getId));
    }

    /**
     * id → 主题名，供列表接口补齐展示字段。
     */
    public Map<Long, String> nameMap() {
        return listAll().stream().collect(Collectors.toMap(IsTheme::getId, IsTheme::getName, (a, b) -> a));
    }

    public IsTheme getById(Long id) {
        return themeMapper.selectById(id);
    }
}
