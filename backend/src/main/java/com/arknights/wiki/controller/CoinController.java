package com.arknights.wiki.controller;

import com.arknights.wiki.aop.LogOperation;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.CoinQuery;
import com.arknights.wiki.dto.CoinVO;
import com.arknights.wiki.entity.IsCoin;
import com.arknights.wiki.security.AdminOnly;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.CoinService;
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
 * 通宝接口（岁的界园志异）。
 */
@RestController
@RequestMapping("/coins")
@RequiredArgsConstructor
public class CoinController {

    private final CoinService coinService;

    @PublicApi
    @GetMapping
    public Result<PageResult<CoinVO>> page(CoinQuery query) {
        return Result.ok(coinService.page(query));
    }

    @PublicApi
    @GetMapping("/types")
    public Result<List<String>> types() {
        return Result.ok(coinService.listCoinTypes());
    }

    @PublicApi
    @GetMapping("/{id}")
    public Result<CoinVO> detail(@PathVariable Long id) {
        return Result.ok(coinService.detail(id));
    }

    @AdminOnly
    @LogOperation("新增通宝")
    @PostMapping
    public Result<Long> create(@RequestBody IsCoin coin) {
        return Result.ok("新增成功", coinService.create(coin));
    }

    @AdminOnly
    @LogOperation("修改通宝")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody IsCoin coin) {
        coin.setId(id);
        coinService.update(coin);
        return Result.ok();
    }

    @AdminOnly
    @LogOperation("删除通宝")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        coinService.delete(id);
        return Result.ok();
    }
}
