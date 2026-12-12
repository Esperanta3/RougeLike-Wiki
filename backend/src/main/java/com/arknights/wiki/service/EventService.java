package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.EventDetailVO;
import com.arknights.wiki.dto.EventQuery;
import com.arknights.wiki.dto.RelatedRelicVO;
import com.arknights.wiki.entity.EventRelic;
import com.arknights.wiki.entity.IsEvent;
import com.arknights.wiki.entity.IsEventOption;
import com.arknights.wiki.entity.IsRelic;
import com.arknights.wiki.mapper.EventRelicMapper;
import com.arknights.wiki.mapper.IsEventMapper;
import com.arknights.wiki.mapper.IsEventOptionMapper;
import com.arknights.wiki.mapper.IsRelicMapper;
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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 事件节点业务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventService {

    private final IsEventMapper eventMapper;
    private final IsEventOptionMapper optionMapper;
    private final EventRelicMapper eventRelicMapper;
    private final IsRelicMapper relicMapper;
    private final ThemeService themeService;

    /**
     * 事件分页查询：支持按主题、类型、层数、关键词筛选。
     *
     * <p>「层数」不是等值匹配，而是判断 floor 落在 [floorMin, floorMax] 区间内，
     * 这类区间查询正是建 (floor_min, floor_max) 联合索引的动机。</p>
     */
    public PageResult<EventDetailVO> page(EventQuery query) {
        LambdaQueryWrapper<IsEvent> wrapper = Wrappers.<IsEvent>lambdaQuery()
                .eq(IsEvent::getStatus, 1);

        if (query.getThemeId() != null) {
            wrapper.eq(IsEvent::getThemeId, query.getThemeId());
        }
        if (StringUtils.hasText(query.getEventType())) {
            wrapper.eq(IsEvent::getEventType, query.getEventType());
        }
        if (query.getFloor() != null) {
            wrapper.le(IsEvent::getFloorMin, query.getFloor())
                    .ge(IsEvent::getFloorMax, query.getFloor());
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(IsEvent::getName, kw).or().like(IsEvent::getDescription, kw));
        }
        wrapper.orderByAsc(IsEvent::getFloorMin).orderByAsc(IsEvent::getId);

        Page<IsEvent> page = eventMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> themeNames = themeService.nameMap();
        // 列表不返回选项与藏品，减少响应体积
        return PageResult.of(page, event -> toVO(event, themeNames, false));
    }

    /**
     * 事件详情：事件 + 选项 + 可能获得的藏品。
     */
    public EventDetailVO detail(Long id) {
        IsEvent event = eventMapper.selectById(id);
        if (event == null) {
            throw BizException.notFound("事件不存在");
        }
        EventDetailVO vo = toVO(event, themeService.nameMap(), true);

        vo.setOptions(optionMapper.selectList(Wrappers.<IsEventOption>lambdaQuery()
                .eq(IsEventOption::getEventId, id)
                .orderByAsc(IsEventOption::getOptionOrder)));

        List<EventRelic> links = eventRelicMapper.selectList(
                Wrappers.<EventRelic>lambdaQuery().eq(EventRelic::getEventId, id));
        if (!links.isEmpty()) {
            List<Long> relicIds = links.stream().map(EventRelic::getRelicId).distinct().toList();
            Map<Long, IsRelic> relicMap = relicMapper.selectByIds(relicIds).stream()
                    .collect(Collectors.toMap(IsRelic::getId, r -> r));
            List<RelatedRelicVO> relics = new ArrayList<>();
            for (EventRelic link : links) {
                IsRelic relic = relicMap.get(link.getRelicId());
                if (relic == null) {
                    continue;
                }
                RelatedRelicVO item = new RelatedRelicVO();
                item.setRelicId(relic.getId());
                item.setName(relic.getName());
                item.setRarity(relic.getRarity());
                item.setRarityLabel(WikiDict.rarityLabel(relic.getRarity()));
                item.setRelicType(relic.getRelicType());
                item.setAcquireType(WikiDict.acquireTypeLabel(link.getAcquireType()));
                item.setProbability(link.getProbability());
                item.setConditionText(link.getConditionText());
                relics.add(item);
            }
            vo.setRelics(relics);
        }
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IsEvent event) {
        validate(event);
        if (themeService.getById(event.getThemeId()) == null) {
            throw new BizException("主题不存在");
        }
        event.setId(null);
        event.setStatus(event.getStatus() == null ? 1 : event.getStatus());
        event.setVersion(0);
        event.setCreateBy(UserContext.require().getId());
        event.setUpdateBy(event.getCreateBy());
        eventMapper.insert(event);
        return event.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IsEvent event) {
        if (event.getId() == null || event.getVersion() == null) {
            throw new BizException("缺少 id 或版本号");
        }
        validate(event);
        event.setUpdateBy(UserContext.require().getId());
        int rows = eventMapper.updateById(event);
        if (rows == 0) {
            throw BizException.conflict("该事件已被他人修改，请刷新后重新编辑");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (eventMapper.selectById(id) == null) {
            throw BizException.notFound("事件不存在");
        }
        eventMapper.deleteById(id);
    }

    /**
     * 事件类型列表（前端筛选下拉用）。
     */
    public List<String> listTypes() {
        return eventMapper.selectList(Wrappers.<IsEvent>lambdaQuery()
                        .select(IsEvent::getEventType)
                        .eq(IsEvent::getStatus, 1)
                        .groupBy(IsEvent::getEventType))
                .stream().map(IsEvent::getEventType).filter(StringUtils::hasText).toList();
    }

    private void validate(IsEvent event) {
        if (!StringUtils.hasText(event.getName())) {
            throw new BizException("事件名称不能为空");
        }
        if (event.getThemeId() == null) {
            throw new BizException("必须指定所属主题");
        }
        if (event.getFloorMin() == null || event.getFloorMax() == null) {
            throw new BizException("出现层数不能为空");
        }
        if (event.getFloorMin() > event.getFloorMax()) {
            throw new BizException("层数下限不能大于上限");
        }
    }

    private EventDetailVO toVO(IsEvent event, Map<Long, String> themeNames, boolean withChildren) {
        EventDetailVO vo = new EventDetailVO();
        vo.setId(event.getId());
        vo.setThemeId(event.getThemeId());
        vo.setThemeName(themeNames.get(event.getThemeId()));
        vo.setName(event.getName());
        vo.setEventType(event.getEventType());
        vo.setDescription(event.getDescription());
        vo.setFloorMin(event.getFloorMin());
        vo.setFloorMax(event.getFloorMax());
        vo.setRepeatable(event.getRepeatable());
        vo.setImageUrl(event.getImageUrl());
        vo.setVersion(event.getVersion());
        vo.setUpdateTime(event.getUpdateTime());
        if (!withChildren) {
            vo.setOptions(null);
            vo.setRelics(null);
        }
        return vo;
    }
}
