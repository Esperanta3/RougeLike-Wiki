package com.arknights.wiki.controller;

import com.arknights.wiki.aop.LogOperation;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.Result;
import com.arknights.wiki.dto.EditRequestSubmit;
import com.arknights.wiki.dto.EditRequestVO;
import com.arknights.wiki.dto.ReviewRequest;
import com.arknights.wiki.dto.RevisionVO;
import com.arknights.wiki.security.AdminOnly;
import com.arknights.wiki.security.PublicApi;
import com.arknights.wiki.service.EditRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 协同编辑接口：提交申请、我的申请、审核、版本历史。
 */
@RestController
@RequestMapping("/edit-requests")
@RequiredArgsConstructor
public class EditRequestController {

    private final EditRequestService editRequestService;

    /**
     * 提交修改申请（普通用户即可）。
     */
    @LogOperation("提交修改申请")
    @PostMapping
    public Result<Long> submit(@Valid @RequestBody EditRequestSubmit request) {
        return Result.ok("已提交，等待管理员审核", editRequestService.submit(request));
    }

    /**
     * 我的申请列表。
     */
    @GetMapping("/mine")
    public Result<PageResult<EditRequestVO>> mine(@RequestParam(required = false) String status,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long size) {
        return Result.ok(editRequestService.myRequests(status, page, size));
    }

    /**
     * 我的申请状态计数（个人中心徽标）。
     */
    @GetMapping("/mine/stat")
    public Result<Map<String, Long>> mineStat() {
        return Result.ok(editRequestService.statOfMine());
    }

    /**
     * 待审核列表（管理员）。
     */
    @AdminOnly
    @GetMapping("/pending")
    public Result<PageResult<EditRequestVO>> pending(@RequestParam(defaultValue = "1") long page,
                                                     @RequestParam(defaultValue = "10") long size) {
        return Result.ok(editRequestService.pending(page, size));
    }

    /**
     * 审核（管理员）。
     */
    @AdminOnly
    @LogOperation("审核修改申请")
    @PostMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody ReviewRequest request) {
        editRequestService.review(id, request);
        return Result.ok(request.isApproved() ? "已通过并落库" : "已驳回", null);
    }

    /**
     * 某个数据的历史版本，公开可查（谁改的、什么时候改的都能看）。
     */
    @PublicApi
    @GetMapping("/revisions")
    public Result<List<RevisionVO>> revisions(@RequestParam String targetType,
                                              @RequestParam Long targetId) {
        return Result.ok(editRequestService.revisions(targetType, targetId));
    }

    /**
     * 管理员把某条数据回滚到历史版本：旧版本的快照写回主表，同时追加一个新版本。
     */
    @AdminOnly
    @LogOperation("回滚历史版本")
    @PostMapping("/revisions/{revisionId}/rollback")
    public Result<RevisionVO> rollback(@PathVariable Long revisionId) {
        return Result.ok("已回滚，并生成新的版本快照", editRequestService.rollback(revisionId));
    }
}
