package com.arknights.wiki.service;

import com.arknights.wiki.dto.ThemeModuleVO;
import com.arknights.wiki.dto.ThemeVO;
import com.arknights.wiki.entity.IsEvent;
import com.arknights.wiki.entity.IsModifier;
import com.arknights.wiki.entity.IsRelic;
import com.arknights.wiki.entity.IsTheme;
import com.arknights.wiki.entity.IsThemeModule;
import com.arknights.wiki.entity.IsToken;
import com.arknights.wiki.mapper.IsEventMapper;
import com.arknights.wiki.mapper.IsModifierMapper;
import com.arknights.wiki.mapper.IsRelicMapper;
import com.arknights.wiki.mapper.IsThemeMapper;
import com.arknights.wiki.mapper.IsThemeModuleMapper;
import com.arknights.wiki.mapper.IsTokenMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.arknights.wiki.common.WikiDict;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 主题服务。
 *
 * <p>主题是数据的第一层维度：同样的「第 3 层」在不同集成战略里含义完全不同，
 * 因此事件与藏品都必须挂在主题下。主题页的模块（收藏品/事件/通宝/零件…）
 * 也由数据决定，见 {@code is_theme_module}。</p>
 */
@Service
@RequiredArgsConstructor
public class ThemeService {

    private final IsThemeMapper themeMapper;
    private final IsThemeModuleMapper moduleMapper;
    private final IsRelicMapper relicMapper;
    private final IsEventMapper eventMapper;
    private final IsTokenMapper tokenMapper;
    private final IsModifierMapper modifierMapper;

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

    /**
     * 主题列表（含各自模块与条目数），用于首页的主题选择。
     */
    public List<ThemeVO> listWithModules() {
        List<IsTheme> themes = listAll();
        if (themes.isEmpty()) {
            return List.of();
        }
        List<Long> themeIds = themes.stream().map(IsTheme::getId).toList();
        Map<Long, List<IsThemeModule>> moduleMap = moduleMapper.selectList(
                        Wrappers.<IsThemeModule>lambdaQuery()
                                .in(IsThemeModule::getThemeId, themeIds)
                                .orderByAsc(IsThemeModule::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(IsThemeModule::getThemeId));

        return themes.stream()
                .map(theme -> toVO(theme, moduleMap.getOrDefault(theme.getId(), List.of())))
                .toList();
    }

    /**
     * 单个主题详情（含模块），主题页用。
     */
    public ThemeVO detail(Long id) {
        IsTheme theme = themeMapper.selectById(id);
        if (theme == null) {
            return null;
        }
        List<IsThemeModule> modules = moduleMapper.selectList(Wrappers.<IsThemeModule>lambdaQuery()
                .eq(IsThemeModule::getThemeId, id)
                .orderByAsc(IsThemeModule::getSortOrder));
        return toVO(theme, modules);
    }

    private ThemeVO toVO(IsTheme theme, List<IsThemeModule> modules) {
        ThemeVO vo = new ThemeVO();
        vo.setId(theme.getId());
        vo.setCode(theme.getCode());
        vo.setName(theme.getName());
        vo.setDescription(theme.getDescription());
        vo.setCoverUrl(theme.getCoverUrl());
        vo.setSortOrder(theme.getSortOrder());

        List<ThemeModuleVO> items = new ArrayList<>();
        for (IsThemeModule module : modules) {
            ThemeModuleVO item = new ThemeModuleVO();
            item.setCode(module.getModuleCode());
            item.setName(module.getModuleName());
            item.setSortOrder(module.getSortOrder());
            item.setEnabled(module.getEnabled() != null && module.getEnabled() == 1);
            item.setCount(item.getEnabled() ? countOf(theme.getId(), module.getModuleCode()) : null);
            items.add(item);
        }
        vo.setModules(items);
        return vo;
    }

    /**
     * 某个模块在某个主题下的条目数；未接入的模块返回 null。
     */
    private Long countOf(Long themeId, String moduleCode) {
        return switch (moduleCode) {
            case "RELIC" -> relicMapper.selectCount(Wrappers.<IsRelic>lambdaQuery()
                    .eq(IsRelic::getThemeId, themeId)
                    .eq(IsRelic::getStatus, 1));
            case "EVENT" -> eventMapper.selectCount(Wrappers.<IsEvent>lambdaQuery()
                    .eq(IsEvent::getThemeId, themeId)
                    .eq(IsEvent::getStatus, 1));
            case "COIN" -> tokenMapper.selectCount(Wrappers.<IsToken>lambdaQuery()
                    .eq(IsToken::getThemeId, themeId)
                    .eq(IsToken::getKind, WikiDict.KIND_COIN)
                    .eq(IsToken::getStatus, 1));
            case "PART" -> tokenMapper.selectCount(Wrappers.<IsToken>lambdaQuery()
                    .eq(IsToken::getThemeId, themeId)
                    .eq(IsToken::getKind, WikiDict.KIND_PART)
                    .eq(IsToken::getStatus, 1));
            case "UTOPIA", "DYSTOPIA", "SHISUI" -> modifierMapper.selectCount(Wrappers.<IsModifier>lambdaQuery()
                    .eq(IsModifier::getThemeId, themeId)
                    .eq(IsModifier::getKind, moduleCode)
                    .eq(IsModifier::getStatus, 1));
            default -> null;
        };
    }
}
