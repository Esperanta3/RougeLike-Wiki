package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.dto.ModifierQuery;
import com.arknights.wiki.dto.ModifierVO;
import com.arknights.wiki.entity.IsModifier;
import com.arknights.wiki.entity.IsModifierStage;
import com.arknights.wiki.mapper.IsModifierMapper;
import com.arknights.wiki.mapper.IsModifierStageMapper;
import com.arknights.wiki.security.UserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 环境词条业务（乌托邦 / 实托邦 / 岁时）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModifierService {

    private static final Set<String> KINDS = Set.of("UTOPIA", "DYSTOPIA", "SHISUI");

    private final IsModifierMapper modifierMapper;
    private final IsModifierStageMapper stageMapper;
    private final ThemeService themeService;

    public PageResult<ModifierVO> page(ModifierQuery query) {
        LambdaQueryWrapper<IsModifier> wrapper = Wrappers.<IsModifier>lambdaQuery()
                .eq(IsModifier::getStatus, 1);

        if (query.getThemeId() != null) {
            wrapper.eq(IsModifier::getThemeId, query.getThemeId());
        }
        if (StringUtils.hasText(query.getKind())) {
            wrapper.eq(IsModifier::getKind, query.getKind());
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(IsModifier::getName, keyword)
                    .or().like(IsModifier::getDescription, keyword));
        }
        wrapper.orderByAsc(IsModifier::getId);

        Page<IsModifier> page = modifierMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        List<Long> ids = page.getRecords().stream().map(IsModifier::getId).toList();
        Map<Long, List<IsModifierStage>> stageMap = ids.isEmpty()
                ? Collections.emptyMap()
                : stageMapper.selectList(Wrappers.<IsModifierStage>lambdaQuery()
                        .in(IsModifierStage::getModifierId, ids)
                        .orderByAsc(IsModifierStage::getStageOrder))
                .stream().collect(Collectors.groupingBy(IsModifierStage::getModifierId));

        Map<Long, String> themeNames = themeService.nameMap();
        return PageResult.of(page, item -> toVO(item, themeNames, stageMap.getOrDefault(item.getId(), List.of())));
    }

    public ModifierVO detail(Long id) {
        IsModifier modifier = modifierMapper.selectById(id);
        if (modifier == null) {
            throw BizException.notFound("词条不存在");
        }
        return toVO(modifier, themeService.nameMap(), stagesOf(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IsModifier modifier) {
        validate(modifier);
        if (themeService.getById(modifier.getThemeId()) == null) {
            throw new BizException("主题不存在");
        }
        modifier.setId(null);
        modifier.setStatus(modifier.getStatus() == null ? 1 : modifier.getStatus());
        modifier.setVersion(0);
        modifier.setCreateBy(UserContext.require().getId());
        modifier.setUpdateBy(modifier.getCreateBy());
        modifierMapper.insert(modifier);
        saveStages(modifier.getId(), modifier.getStages());
        return modifier.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IsModifier modifier) {
        if (modifier.getId() == null || modifier.getVersion() == null) {
            throw new BizException("缺少 id 或版本号");
        }
        validate(modifier);
        modifier.setUpdateBy(UserContext.require().getId());
        int rows = modifierMapper.updateById(modifier);
        if (rows == 0) {
            throw BizException.conflict("该词条已被他人修改，请刷新后重新编辑");
        }
        // stages 为 null 表示本次不调整阶段；传空数组表示清空
        if (modifier.getStages() != null) {
            saveStages(modifier.getId(), modifier.getStages());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (modifierMapper.selectById(id) == null) {
            throw BizException.notFound("词条不存在");
        }
        modifierMapper.deleteById(id);
        stageMapper.delete(Wrappers.<IsModifierStage>lambdaQuery().eq(IsModifierStage::getModifierId, id));
    }

    /**
     * 用「删除后重插」的方式替换阶段列表，顺序由列表下标决定，避免 stage_order 冲突。
     */
    private void saveStages(Long modifierId, List<IsModifierStage> stages) {
        stageMapper.delete(Wrappers.<IsModifierStage>lambdaQuery().eq(IsModifierStage::getModifierId, modifierId));
        if (stages == null) {
            return;
        }
        int order = 0;
        for (IsModifierStage stage : stages) {
            if (!StringUtils.hasText(stage.getStageName())) {
                throw new BizException("阶段名称不能为空");
            }
            order += 1;
            stage.setId(null);
            stage.setModifierId(modifierId);
            stage.setStageOrder(order);
            stageMapper.insert(stage);
        }
    }

    private List<IsModifierStage> stagesOf(Long modifierId) {
        return stageMapper.selectList(Wrappers.<IsModifierStage>lambdaQuery()
                .eq(IsModifierStage::getModifierId, modifierId)
                .orderByAsc(IsModifierStage::getStageOrder));
    }

    private void validate(IsModifier modifier) {
        if (!StringUtils.hasText(modifier.getName())) {
            throw new BizException("名称不能为空");
        }
        if (modifier.getThemeId() == null) {
            throw new BizException("必须指定所属主题");
        }
        if (!StringUtils.hasText(modifier.getKind()) || !KINDS.contains(modifier.getKind())) {
            throw new BizException("类型只能是 UTOPIA / DYSTOPIA / SHISUI");
        }
    }

    private ModifierVO toVO(IsModifier modifier, Map<Long, String> themeNames, List<IsModifierStage> stages) {
        ModifierVO vo = new ModifierVO();
        vo.setId(modifier.getId());
        vo.setThemeId(modifier.getThemeId());
        vo.setThemeName(themeNames.get(modifier.getThemeId()));
        vo.setKind(modifier.getKind());
        vo.setName(modifier.getName());
        vo.setDescription(modifier.getDescription());
        vo.setVersion(modifier.getVersion());
        vo.setUpdateTime(modifier.getUpdateTime());
        List<ModifierVO.StageVO> list = new ArrayList<>();
        for (IsModifierStage stage : stages) {
            ModifierVO.StageVO item = new ModifierVO.StageVO();
            item.setStageOrder(stage.getStageOrder());
            item.setStageName(stage.getStageName());
            item.setEffect(stage.getEffect());
            list.add(item);
        }
        vo.setStages(list);
        return vo;
    }
}
