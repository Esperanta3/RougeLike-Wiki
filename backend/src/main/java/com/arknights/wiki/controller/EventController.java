package com.arknights.wiki.controller;

import com.arknights.wiki.aop.LogOperation;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.EventDetailVO;
import com.arknights.wiki.dto.EventQuery;
import com.arknights.wiki.entity.IsEvent;
import com.arknights.wiki.security.AdminOnly;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.EventService;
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
 * 事件节点接口。
 */
@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    @PublicApi
    @GetMapping
    public Result<PageResult<EventDetailVO>> page(EventQuery query) {
        return Result.ok(eventService.page(query));
    }

    @PublicApi
    @GetMapping("/types")
    public Result<List<String>> types() {
        return Result.ok(eventService.listTypes());
    }

    @PublicApi
    @GetMapping("/{id}")
    public Result<EventDetailVO> detail(@PathVariable Long id) {
        return Result.ok(eventService.detail(id));
    }

    @AdminOnly
    @LogOperation("新增事件")
    @PostMapping
    public Result<Long> create(@RequestBody IsEvent event) {
        return Result.ok("新增成功", eventService.create(event));
    }

    @AdminOnly
    @LogOperation("修改事件")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody IsEvent event) {
        event.setId(id);
        eventService.update(event);
        return Result.ok();
    }

    @AdminOnly
    @LogOperation("删除事件")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        eventService.delete(id);
        return Result.ok();
    }
}
