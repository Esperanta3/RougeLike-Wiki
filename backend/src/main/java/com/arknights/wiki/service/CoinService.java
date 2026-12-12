package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.CoinQuery;
import com.arknights.wiki.dto.CoinVO;
import com.arknights.wiki.entity.IsCoin;
import com.arknights.wiki.mapper.IsCoinMapper;
import com.arknights.wiki.security.UserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * 通宝业务：浏览筛选、详情、管理员维护。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CoinService {

    private final IsCoinMapper coinMapper;
    private final ThemeService themeService;

    /**
     * 通宝分页查询：按主题 / 类别 / 稀有度 / 关键词筛选。
     */
    public PageResult<CoinVO> page(CoinQuery query) {
        LambdaQueryWrapper<IsCoin> wrapper = Wrappers.<IsCoin>lambdaQuery()
                .eq(IsCoin::getStatus, 1);

        if (query.getThemeId() != null) {
            wrapper.eq(IsCoin::getThemeId, query.getThemeId());
        }
        if (StringUtils.hasText(query.getCoinType())) {
            wrapper.eq(IsCoin::getCoinType, query.getCoinType());
        }
        if (StringUtils.hasText(query.getRarity())) {
            if ("NONE".equalsIgnoreCase(query.getRarity())) {
                wrapper.isNull(IsCoin::getRarity);
            } else {
                wrapper.eq(IsCoin::getRarity, query.getRarity());
            }
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(IsCoin::getName, keyword)
                    .or().like(IsCoin::getDescription, keyword)
                    .or().like(IsCoin::getEffect, keyword));
        }
        wrapper.orderByAsc(IsCoin::getCoinType).orderByAsc(IsCoin::getRarity).orderByAsc(IsCoin::getId);

        Page<IsCoin> page = coinMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> themeNames = themeService.nameMap();
        return PageResult.of(page, coin -> toVO(coin, themeNames));
    }

    /**
     * 通宝详情。
     */
    public CoinVO detail(Long id) {
        IsCoin coin = coinMapper.selectById(id);
        if (coin == null) {
            throw BizException.notFound("通宝不存在");
        }
        return toVO(coin, themeService.nameMap());
    }

    /**
     * 通宝类别列表（前端筛选下拉用）。
     */
    public List<String> listCoinTypes() {
        return coinMapper.selectList(Wrappers.<IsCoin>lambdaQuery()
                        .select(IsCoin::getCoinType)
                        .eq(IsCoin::getStatus, 1)
                        .groupBy(IsCoin::getCoinType)
                        .orderByAsc(IsCoin::getCoinType))
                .stream().map(IsCoin::getCoinType).filter(StringUtils::hasText).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IsCoin coin) {
        validate(coin);
        if (themeService.getById(coin.getThemeId()) == null) {
            throw new BizException("主题不存在");
        }
        coin.setId(null);
        coin.setStatus(coin.getStatus() == null ? 1 : coin.getStatus());
        coin.setVersion(0);
        coin.setCreateBy(UserContext.require().getId());
        coin.setUpdateBy(coin.getCreateBy());
        coinMapper.insert(coin);
        return coin.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IsCoin coin) {
        if (coin.getId() == null || coin.getVersion() == null) {
            throw new BizException("缺少 id 或版本号");
        }
        validate(coin);
        coin.setUpdateBy(UserContext.require().getId());
        int rows = coinMapper.updateById(coin);
        if (rows == 0) {
            throw BizException.conflict("该通宝已被他人修改，请刷新后重新编辑");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (coinMapper.selectById(id) == null) {
            throw BizException.notFound("通宝不存在");
        }
        coinMapper.deleteById(id);
    }

    private void validate(IsCoin coin) {
        if (!StringUtils.hasText(coin.getName())) {
            throw new BizException("通宝名称不能为空");
        }
        if (coin.getThemeId() == null) {
            throw new BizException("必须指定所属主题");
        }
        if (!StringUtils.hasText(coin.getCoinType())) {
            throw new BizException("必须指定通宝类别（花/厉/衡）");
        }
        if (StringUtils.hasText(coin.getRarity()) && !coin.getRarity().matches("^t[0-9]$")) {
            throw new BizException("稀有度只能是 t0-t3，或留空表示未标注");
        }
    }

    private CoinVO toVO(IsCoin coin, Map<Long, String> themeNames) {
        CoinVO vo = new CoinVO();
        vo.setId(coin.getId());
        vo.setThemeId(coin.getThemeId());
        vo.setThemeName(themeNames.get(coin.getThemeId()));
        vo.setCoinType(coin.getCoinType());
        vo.setName(coin.getName());
        vo.setRarity(coin.getRarity());
        vo.setRarityLabel(WikiDict.rarityLabel(coin.getRarity()));
        vo.setDescription(coin.getDescription());
        vo.setEffect(coin.getEffect());
        vo.setVersion(coin.getVersion());
        vo.setUpdateTime(coin.getUpdateTime());
        return vo;
    }
}
