package com.arknights.wiki.service;

import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.OperationLogVO;
import com.arknights.wiki.entity.SysOperationLog;
import com.arknights.wiki.entity.SysUser;
import com.arknights.wiki.mapper.SysOperationLogMapper;
import com.arknights.wiki.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 管理员操作动态：从 sys_operation_log 中取最近的成功操作。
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
}
