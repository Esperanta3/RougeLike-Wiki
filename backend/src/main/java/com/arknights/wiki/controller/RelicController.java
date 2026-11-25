package com.arknights.wiki.controller;

import com.arknights.wiki.aop.LogOperation;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.RelicQuery;
import com.arknights.wiki.dto.RelicVO;
import com.arknights.wiki.entity.IsRelic;
import com.arknights.wiki.security.AdminOnly;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.RelicService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 藏品池接口。
 */
@RestController
@RequestMapping("/relics")
@RequiredArgsConstructor
public class RelicController {

    private final RelicService relicService;

    /**
     * 藏品池分页 + 筛选。公开访问，未登录也能查。
     */
    @PublicApi
    @GetMapping
    public Result<PageResult<RelicVO>> page(RelicQuery query) {
        return Result.ok(relicService.page(query));
    }

    /**
     * 可筛选的类型列表。
     */
    @PublicApi
    @GetMapping("/types")
    public Result<List<String>> types() {
        return Result.ok(relicService.listTypes());
    }

    /**
     * 藏品详情（含相关事件）。声明在 /types 之后避免路径冲突。
     */
    @PublicApi
    @GetMapping("/{id}")
    public Result<RelicVO> detail(@PathVariable Long id) {
        return Result.ok(relicService.detail(id));
    }

    @AdminOnly
    @LogOperation("新增藏品")
    @PostMapping
    public Result<Long> create(@RequestBody IsRelic relic) {
        return Result.ok("新增成功", relicService.create(relic));
    }

    @AdminOnly
    @LogOperation("修改藏品")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody IsRelic relic) {
        relic.setId(id);
        relicService.update(relic);
        return Result.ok();
    }

    @AdminOnly
    @LogOperation("删除藏品")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        relicService.delete(id);
        return Result.ok();
    }

    /**
     * 收藏 / 取消收藏，需要登录。
     */
    @PostMapping("/{id}/favorite")
    public Result<Boolean> toggleFavorite(@PathVariable Long id) {
        return Result.ok(relicService.toggleFavorite(id));
    }
}
