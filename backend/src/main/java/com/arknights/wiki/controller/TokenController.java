package com.arknights.wiki.controller;

import com.arknights.wiki.aop.LogOperation;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.TokenQuery;
import com.arknights.wiki.dto.TokenVO;
import com.arknights.wiki.entity.IsToken;
import com.arknights.wiki.security.AdminOnly;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 通宝 / 零件接口。前端用 kind 区分两类：COIN / PART。
 */
@RestController
@RequestMapping("/tokens")
@RequiredArgsConstructor
public class TokenController {

    private final TokenService tokenService;

    @PublicApi
    @GetMapping
    public Result<PageResult<TokenVO>> page(TokenQuery query) {
        return Result.ok(tokenService.page(query));
    }

    @PublicApi
    @GetMapping("/categories")
    public Result<List<String>> categories(@RequestParam(required = false) String kind) {
        return Result.ok(tokenService.listCategories(kind));
    }

    @PublicApi
    @GetMapping("/{id}")
    public Result<TokenVO> detail(@PathVariable Long id) {
        return Result.ok(tokenService.detail(id));
    }

    @AdminOnly
    @LogOperation("新增通宝/零件")
    @PostMapping
    public Result<Long> create(@RequestBody IsToken token) {
        return Result.ok("新增成功", tokenService.create(token));
    }

    @AdminOnly
    @LogOperation("修改通宝/零件")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody IsToken token) {
        token.setId(id);
        tokenService.update(token);
        return Result.ok();
    }

    @AdminOnly
    @LogOperation("删除通宝/零件")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        tokenService.delete(id);
        return Result.ok();
    }
}
