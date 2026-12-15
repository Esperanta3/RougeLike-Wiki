package com.arknights.wiki.controller;

import com.arknights.wiki.aop.LogOperation;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.ModifierQuery;
import com.arknights.wiki.dto.ModifierVO;
import com.arknights.wiki.entity.IsModifier;
import com.arknights.wiki.security.AdminOnly;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.ModifierService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 环境词条接口（乌托邦 / 实托邦 / 岁时）。
 */
@RestController
@RequestMapping("/modifiers")
@RequiredArgsConstructor
public class ModifierController {

    private final ModifierService modifierService;

    @PublicApi
    @GetMapping
    public Result<PageResult<ModifierVO>> page(ModifierQuery query) {
        return Result.ok(modifierService.page(query));
    }

    @PublicApi
    @GetMapping("/{id}")
    public Result<ModifierVO> detail(@PathVariable Long id) {
        return Result.ok(modifierService.detail(id));
    }

    @AdminOnly
    @LogOperation("新增环境词条")
    @PostMapping
    public Result<Long> create(@RequestBody IsModifier modifier) {
        return Result.ok("新增成功", modifierService.create(modifier));
    }

    @AdminOnly
    @LogOperation("修改环境词条")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody IsModifier modifier) {
        modifier.setId(id);
        modifierService.update(modifier);
        return Result.ok();
    }

    @AdminOnly
    @LogOperation("删除环境词条")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        modifierService.delete(id);
        return Result.ok();
    }
}
