package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.TokenQuery;
import com.arknights.wiki.dto.TokenVO;
import com.arknights.wiki.entity.IsToken;
import com.arknights.wiki.mapper.IsTokenMapper;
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
import java.util.Set;

/**
 * 通宝 / 零件业务。
 *
 * <p>两者共用 is_token 表，本服务通过 kind 区分，不重复写两套逻辑。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private static final Set<String> KINDS = Set.of(WikiDict.KIND_COIN, WikiDict.KIND_PART);

    private final IsTokenMapper tokenMapper;
    private final ThemeService themeService;

    public PageResult<TokenVO> page(TokenQuery query) {
        LambdaQueryWrapper<IsToken> wrapper = Wrappers.<IsToken>lambdaQuery()
                .eq(IsToken::getStatus, 1);

        if (StringUtils.hasText(query.getKind())) {
            wrapper.eq(IsToken::getKind, query.getKind());
        }
        if (query.getThemeId() != null) {
            wrapper.eq(IsToken::getThemeId, query.getThemeId());
        }
        if (StringUtils.hasText(query.getCategory())) {
            wrapper.eq(IsToken::getCategory, query.getCategory());
        }
        if (StringUtils.hasText(query.getRarity())) {
            if ("NONE".equalsIgnoreCase(query.getRarity())) {
                wrapper.isNull(IsToken::getRarity);
            } else {
                wrapper.eq(IsToken::getRarity, query.getRarity());
            }
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(IsToken::getName, keyword)
                    .or().like(IsToken::getDescription, keyword)
                    .or().like(IsToken::getEffect, keyword));
        }
        wrapper.orderByAsc(IsToken::getCategory).orderByAsc(IsToken::getRarity).orderByAsc(IsToken::getId);

        Page<IsToken> page = tokenMapper.selectPage(new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> themeNames = themeService.nameMap();
        return PageResult.of(page, token -> toVO(token, themeNames));
    }

    public TokenVO detail(Long id) {
        IsToken token = tokenMapper.selectById(id);
        if (token == null) {
            throw BizException.notFound("该条目不存在");
        }
        return toVO(token, themeService.nameMap());
    }

    /**
     * 某一类（通宝/零件）的类别列表，前端筛选下拉用。
     */
    public List<String> listCategories(String kind) {
        return tokenMapper.selectList(Wrappers.<IsToken>lambdaQuery()
                        .select(IsToken::getCategory)
                        .eq(IsToken::getStatus, 1)
                        .eq(StringUtils.hasText(kind), IsToken::getKind, kind)
                        .groupBy(IsToken::getCategory)
                        .orderByAsc(IsToken::getCategory))
                .stream().map(IsToken::getCategory).filter(StringUtils::hasText).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IsToken token) {
        validate(token);
        if (themeService.getById(token.getThemeId()) == null) {
            throw new BizException("主题不存在");
        }
        token.setId(null);
        token.setStatus(token.getStatus() == null ? 1 : token.getStatus());
        token.setVersion(0);
        token.setCreateBy(UserContext.require().getId());
        token.setUpdateBy(token.getCreateBy());
        tokenMapper.insert(token);
        return token.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IsToken token) {
        if (token.getId() == null || token.getVersion() == null) {
            throw new BizException("缺少 id 或版本号");
        }
        validate(token);
        token.setUpdateBy(UserContext.require().getId());
        int rows = tokenMapper.updateById(token);
        if (rows == 0) {
            throw BizException.conflict("该条目已被他人修改，请刷新后重新编辑");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (tokenMapper.selectById(id) == null) {
            throw BizException.notFound("该条目不存在");
        }
        tokenMapper.deleteById(id);
    }

    private void validate(IsToken token) {
        if (!StringUtils.hasText(token.getName())) {
            throw new BizException("名称不能为空");
        }
        if (token.getThemeId() == null) {
            throw new BizException("必须指定所属主题");
        }
        if (!StringUtils.hasText(token.getKind()) || !KINDS.contains(token.getKind())) {
            throw new BizException("类型只能是 COIN（通宝）或 PART（零件）");
        }
        if (!StringUtils.hasText(token.getCategory())) {
            throw new BizException("必须指定类别");
        }
        if (StringUtils.hasText(token.getRarity()) && !token.getRarity().matches("^t[0-9]$")) {
            throw new BizException("稀有度只能是 t0-t3，或留空表示未标注");
        }
    }

    private TokenVO toVO(IsToken token, Map<Long, String> themeNames) {
        TokenVO vo = new TokenVO();
        vo.setId(token.getId());
        vo.setThemeId(token.getThemeId());
        vo.setThemeName(themeNames.get(token.getThemeId()));
        vo.setKind(token.getKind());
        vo.setCategory(token.getCategory());
        vo.setName(token.getName());
        vo.setRarity(token.getRarity());
        vo.setRarityLabel(WikiDict.rarityLabel(token.getRarity()));
        vo.setDescription(token.getDescription());
        vo.setEffect(token.getEffect());
        vo.setVersion(token.getVersion());
        vo.setUpdateTime(token.getUpdateTime());
        return vo;
    }
}
