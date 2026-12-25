package com.arknights.wiki.service;

import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.OperationLogDetailVO;
import com.arknights.wiki.dto.OperationLogQuery;
import com.arknights.wiki.dto.OperationLogVO;
import com.arknights.wiki.entity.SysOperationLog;
import com.arknights.wiki.entity.SysUser;
import com.arknights.wiki.mapper.SysOperationLogMapper;
import com.arknights.wiki.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 操作日志：管理员分页审计与登录后的管理员动态公告。
 */
@Service
@RequiredArgsConstructor
public class OperationLogService {

    private static final int MAX_LIMIT = 20;

    private final SysOperationLogMapper logMapper;
    private final SysUserMapper userMapper;

    /**
     * 最近的管理员操作。只取管理员账号留下的成功记录，避免把普通用户的
     * 「提交修改申请」也混进来。
     */
    public List<OperationLogVO> recent(int limit) {
        int size = Math.min(Math.max(limit, 1), MAX_LIMIT);
        List<Long> adminIds = userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getRole, WikiDict.ROLE_ADMIN))
                .stream()
                .map(SysUser::getId)
                .toList();
        if (adminIds.isEmpty()) {
            return List.of();
        }
        List<SysOperationLog> logs = logMapper.selectList(Wrappers.<SysOperationLog>lambdaQuery()
                .eq(SysOperationLog::getSuccess, 1)
                .in(SysOperationLog::getUserId, adminIds)
                .orderByDesc(SysOperationLog::getId)
                .last("LIMIT " + size));
        return logs.stream().map(log -> {
            OperationLogVO vo = new OperationLogVO();
            vo.setId(log.getId());
            vo.setUsername(log.getUsername());
            vo.setOperation(log.getOperation());
            vo.setModule(log.getModule());
            vo.setCreateTime(log.getCreateTime());
            return vo;
        }).toList();
    }

    /**
     * 管理员操作日志列表：支持关键词与成功状态筛选，按时间倒序分页。
     */
    public PageResult<OperationLogDetailVO> page(OperationLogQuery query) {
        LambdaQueryWrapper<SysOperationLog> wrapper = Wrappers.<SysOperationLog>lambdaQuery();
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(SysOperationLog::getUsername, keyword)
                    .or().like(SysOperationLog::getOperation, keyword)
                    .or().like(SysOperationLog::getModule, keyword)
                    .or().like(SysOperationLog::getRequestUri, keyword)
                    .or().like(SysOperationLog::getIp, keyword)
                    .or().like(SysOperationLog::getErrorMsg, keyword));
        }
        if (query.getSuccess() != null) {
            wrapper.eq(SysOperationLog::getSuccess, query.getSuccess());
        }
        wrapper.orderByDesc(SysOperationLog::getId);

        long current = Math.max(1, query.getPage());
        long size = Math.min(Math.max(1, query.getSize()), 100);
        Page<SysOperationLog> page = logMapper.selectPage(new Page<>(current, size), wrapper);
        return PageResult.of(page, this::toDetailVO);
    }

    private OperationLogDetailVO toDetailVO(SysOperationLog log) {
        OperationLogDetailVO vo = new OperationLogDetailVO();
        vo.setId(log.getId());
        vo.setUserId(log.getUserId());
        vo.setUsername(log.getUsername());
        vo.setModule(log.getModule());
        vo.setOperation(log.getOperation());
        vo.setMethod(log.getMethod());
        vo.setRequestUri(log.getRequestUri());
        vo.setRequestParam(log.getRequestParam());
        vo.setIp(log.getIp());
        vo.setCostMs(log.getCostMs());
        vo.setSuccess(log.getSuccess());
        vo.setErrorMsg(log.getErrorMsg());
        vo.setCreateTime(log.getCreateTime());
        return vo;
    }
}
