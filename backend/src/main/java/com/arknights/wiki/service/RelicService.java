package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.RelicQuery;
import com.arknights.wiki.dto.RelicVO;
import com.arknights.wiki.dto.RelatedEventVO;
import com.arknights.wiki.entity.EventRelic;
import com.arknights.wiki.entity.IsEvent;
import com.arknights.wiki.entity.IsFavorite;
import com.arknights.wiki.entity.IsRelic;
import com.arknights.wiki.mapper.EventRelicMapper;
import com.arknights.wiki.mapper.IsEventMapper;
import com.arknights.wiki.mapper.IsFavoriteMapper;
import com.arknights.wiki.mapper.IsRelicMapper;
import com.arknights.wiki.security.LoginUser;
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
 * 藏品池业务：筛选、详情、收藏、管理员增删改。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RelicService {

    private final IsRelicMapper relicMapper;
    private final EventRelicMapper eventRelicMapper;
    private final IsEventMapper eventMapper;
    private final IsFavoriteMapper favoriteMapper;
    private final ThemeService themeService;

    /**
     * 藏品池分页查询，支持主题 / 稀有度 / 类型 / 关键词 / 只看收藏。
     */
    public PageResult<RelicVO> page(RelicQuery query) {
        LambdaQueryWrapper<IsRelic> wrapper = Wrappers.<IsRelic>lambdaQuery()
                .eq(IsRelic::getStatus, 1);

        if (query.getThemeId() != null) {
            wrapper.eq(IsRelic::getThemeId, query.getThemeId());
        }
        if (StringUtils.hasText(query.getRarity())) {
            // NONE 是「筛选未标注」的约定值：界园藏品整列没有稀有度
            if ("NONE".equalsIgnoreCase(query.getRarity())) {
                wrapper.isNull(IsRelic::getRarity);
            } else {
                wrapper.eq(IsRelic::getRarity, query.getRarity());
            }
        }
        if (StringUtils.hasText(query.getRelicType())) {
            wrapper.eq(IsRelic::getRelicType, query.getRelicType());
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            // 用 and(...) 包一层，避免 or 把上面的 eq 条件“或”掉
            wrapper.and(w -> w.like(IsRelic::getName, kw)
                    .or().like(IsRelic::getDescription, kw)
                    .or().like(IsRelic::getEffect, kw));
        }

        Set<Long> favorites = currentFavoriteIds();
        if (Boolean.TRUE.equals(query.getOnlyFavorite())) {
            if (favorites.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0, query.getPage(), query.getSize());
            }
            wrapper.in(IsRelic::getId, favorites);
        }

        wrapper.orderByDesc(IsRelic::getRarity).orderByAsc(IsRelic::getId);

        Page<IsRelic> page = relicMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> themeNames = themeService.nameMap();
        return PageResult.of(page, relic -> toVO(relic, themeNames, favorites));
    }

    /**
     * 藏品详情：附带“哪些事件会产出它”，把 M:N 关系真正用起来。
     */
    public RelicVO detail(Long id) {
        IsRelic relic = relicMapper.selectById(id);
        if (relic == null) {
            throw BizException.notFound("藏品不存在");
        }
        Map<Long, String> themeNames = themeService.nameMap();
        RelicVO vo = toVO(relic, themeNames, currentFavoriteIds());

        List<EventRelic> links = eventRelicMapper.selectList(
                Wrappers.<EventRelic>lambdaQuery().eq(EventRelic::getRelicId, id));
        if (!links.isEmpty()) {
            List<Long> eventIds = links.stream().map(EventRelic::getEventId).distinct().toList();
            Map<Long, IsEvent> eventMap = eventMapper.selectByIds(eventIds).stream()
                    .collect(Collectors.toMap(IsEvent::getId, e -> e));
            List<RelatedEventVO> related = new ArrayList<>();
            for (EventRelic link : links) {
                IsEvent event = eventMap.get(link.getEventId());
                if (event == null) {
                    continue;
                }
                RelatedEventVO item = new RelatedEventVO();
                item.setEventId(event.getId());
                item.setEventName(event.getName());
                item.setEventType(event.getEventType());
                item.setFloorMin(event.getFloorMin());
                item.setFloorMax(event.getFloorMax());
                item.setAcquireType(WikiDict.acquireTypeLabel(link.getAcquireType()));
                related.add(item);
            }
            vo.setRelatedEvents(related);
        }
        return vo;
    }

    /**
     * 管理员新增藏品。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(IsRelic relic) {
        validate(relic);
        if (themeService.getById(relic.getThemeId()) == null) {
            throw new BizException("主题不存在");
        }
        relic.setId(null);
        relic.setStatus(relic.getStatus() == null ? 1 : relic.getStatus());
        relic.setVersion(0);
        relic.setCreateBy(UserContext.require().getId());
        relic.setUpdateBy(relic.getCreateBy());
        relicMapper.insert(relic);
        return relic.getId();
    }

    /**
     * 管理员修改藏品：走乐观锁，版本不一致说明期间有人改过。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(IsRelic relic) {
        if (relic.getId() == null || relic.getVersion() == null) {
            throw new BizException("缺少 id 或版本号");
        }
        validate(relic);
        relic.setUpdateBy(UserContext.require().getId());
        int rows = relicMapper.updateById(relic);
        if (rows == 0) {
            throw BizException.conflict("该藏品已被他人修改，请刷新后重新编辑");
        }
    }

    /**
     * 管理员删除藏品（逻辑删除）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        IsRelic relic = relicMapper.selectById(id);
        if (relic == null) {
            throw BizException.notFound("藏品不存在");
        }
        relicMapper.deleteById(id);
    }

    /**
     * 收藏 / 取消收藏，返回操作后的状态。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFavorite(Long relicId) {
        Long userId = UserContext.userId();
        if (relicMapper.selectById(relicId) == null) {
            throw BizException.notFound("藏品不存在");
        }
        IsFavorite existing = favoriteMapper.selectOne(Wrappers.<IsFavorite>lambdaQuery()
                .eq(IsFavorite::getUserId, userId)
                .eq(IsFavorite::getRelicId, relicId));
        if (existing != null) {
            favoriteMapper.deleteById(existing.getId());
            return false;
        }
        IsFavorite favorite = new IsFavorite();
        favorite.setUserId(userId);
        favorite.setRelicId(relicId);
        favoriteMapper.insert(favorite);
        return true;
    }

    /**
     * 藏品可选的类型列表（前端筛选下拉用）。
     */
    public List<String> listTypes() {
        return relicMapper.selectList(Wrappers.<IsRelic>lambdaQuery()
                        .select(IsRelic::getRelicType)
                        .eq(IsRelic::getStatus, 1)
                        .groupBy(IsRelic::getRelicType))
                .stream().map(IsRelic::getRelicType).filter(StringUtils::hasText).toList();
    }

    private void validate(IsRelic relic) {
        if (!StringUtils.hasText(relic.getName())) {
            throw new BizException("藏品名称不能为空");
        }
        if (relic.getThemeId() == null) {
            throw new BizException("必须指定所属主题");
        }
        // 稀有度允许为空（数据源未标注），有值时必须是 t0-t3
        if (StringUtils.hasText(relic.getRarity()) && !relic.getRarity().matches("^t[0-9]$")) {
            throw new BizException("稀有度只能是 t0-t3，或留空表示未标注");
        }
    }

    /**
     * 当前登录用户的收藏 id 集合；未登录返回空集合。
     */
    private Set<Long> currentFavoriteIds() {
        LoginUser user = UserContext.get();
        if (user == null) {
            return Collections.emptySet();
        }
        return favoriteMapper.selectList(Wrappers.<IsFavorite>lambdaQuery()
                        .eq(IsFavorite::getUserId, user.getId()))
                .stream().map(IsFavorite::getRelicId).collect(Collectors.toSet());
    }

    private RelicVO toVO(IsRelic relic, Map<Long, String> themeNames, Set<Long> favorites) {
        RelicVO vo = new RelicVO();
        vo.setId(relic.getId());
        vo.setThemeId(relic.getThemeId());
        vo.setThemeName(themeNames.get(relic.getThemeId()));
        vo.setCode(relic.getCode());
        vo.setName(relic.getName());
        vo.setDescription(relic.getDescription());
        vo.setEffect(relic.getEffect());
        vo.setRarity(relic.getRarity());
        vo.setRarityLabel(WikiDict.rarityLabel(relic.getRarity()));
        vo.setRelicType(relic.getRelicType());
        vo.setPrice(relic.getPrice());
        vo.setTradePrice(relic.getTradePrice());
        vo.setTradeable(relic.getTradeable());
        vo.setRemark(relic.getRemark());
        vo.setSource(relic.getSource());
        vo.setIconUrl(relic.getIconUrl());
        vo.setVersion(relic.getVersion());
        vo.setUpdateTime(relic.getUpdateTime());
        vo.setFavorite(favorites.contains(relic.getId()));
        return vo;
    }
}
