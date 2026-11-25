package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.EditRequestSubmit;
import com.arknights.wiki.dto.EditRequestVO;
import com.arknights.wiki.dto.ReviewRequest;
import com.arknights.wiki.entity.IsEditRequest;
import com.arknights.wiki.entity.IsEvent;
import com.arknights.wiki.entity.IsRelic;
import com.arknights.wiki.entity.IsRevision;
import com.arknights.wiki.entity.SysUser;
import com.arknights.wiki.entity.UserProfile;
import com.arknights.wiki.mapper.IsEditRequestMapper;
import com.arknights.wiki.mapper.IsEventMapper;
import com.arknights.wiki.mapper.IsRelicMapper;
import com.arknights.wiki.mapper.IsRevisionMapper;
import com.arknights.wiki.mapper.SysUserMapper;
import com.arknights.wiki.mapper.UserProfileMapper;
import com.arknights.wiki.security.UserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 协同编辑的核心：提交申请 → 管理员审核 → 落库 → 留版本。
 *
 * <p>为什么不让用户直接改？Wiki 的内容质量就是这个项目的“业务正确性”：
 * 任何人都能提交，但只有审核通过的改动才会进入正式数据，
 * 同时整个过程留痕，可追溯、可回滚。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EditRequestService {

    private static final Set<String> TARGET_TYPES = Set.of(WikiDict.TARGET_RELIC, WikiDict.TARGET_EVENT);
    private static final Set<String> ACTIONS =
            Set.of(WikiDict.ACTION_CREATE, WikiDict.ACTION_UPDATE, WikiDict.ACTION_DELETE);

    private final IsEditRequestMapper requestMapper;
    private final IsRelicMapper relicMapper;
    private final IsEventMapper eventMapper;
    private final IsRevisionMapper revisionMapper;
    private final SysUserMapper userMapper;
    private final UserProfileMapper profileMapper;
    private final ObjectMapper objectMapper;

    /**
     * 提交修改申请。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(EditRequestSubmit dto) {
        Long userId = UserContext.require().getId();
        String targetType = dto.getTargetType().toUpperCase();
        String action = dto.getAction().toUpperCase();

        if (!TARGET_TYPES.contains(targetType)) {
            throw new BizException("不支持的修改目标类型: " + targetType);
        }
        if (!ACTIONS.contains(action)) {
            throw new BizException("不支持的操作类型: " + action);
        }

        String beforeJson = null;
        String targetName = null;
        Long targetId = dto.getTargetId();

        if (WikiDict.ACTION_CREATE.equals(action)) {
            targetName = String.valueOf(dto.getAfter().getOrDefault("name", "未命名"));
        } else {
            if (targetId == null) {
                throw new BizException("修改已有数据时必须指定 targetId");
            }
            // before 由服务端现场读取，前端无法伪造
            if (WikiDict.TARGET_RELIC.equals(targetType)) {
                IsRelic current = relicMapper.selectById(targetId);
                if (current == null) {
                    throw BizException.notFound("要修改的藏品不存在");
                }
                beforeJson = writeJson(current);
                targetName = current.getName();
            } else {
                IsEvent current = eventMapper.selectById(targetId);
                if (current == null) {
                    throw BizException.notFound("要修改的事件不存在");
                }
                beforeJson = writeJson(current);
                targetName = current.getName();
            }
        }

        // 同一用户对同一目标的重复待审申请直接拦掉，避免刷单
        Long pending = requestMapper.selectCount(Wrappers.<IsEditRequest>lambdaQuery()
                .eq(IsEditRequest::getUserId, userId)
                .eq(IsEditRequest::getTargetType, targetType)
                .eq(IsEditRequest::getStatus, WikiDict.STATUS_PENDING)
                .eq(targetId != null, IsEditRequest::getTargetId, targetId)
                .isNull(targetId == null, IsEditRequest::getTargetId));
        if (pending != null && pending > 0) {
            throw new BizException("你对这条数据已有待审核的申请，请等待处理");
        }

        IsEditRequest request = new IsEditRequest();
        request.setUserId(userId);
        request.setTargetType(targetType);
        request.setTargetId(targetId);
        request.setTargetName(targetName);
        request.setAction(action);
        request.setBeforeJson(beforeJson);
        request.setAfterJson(WikiDict.ACTION_DELETE.equals(action) ? null : writeJson(dto.getAfter()));
        request.setReason(dto.getReason());
        request.setStatus(WikiDict.STATUS_PENDING);
        requestMapper.insert(request);

        log.info("新修改申请: id={}, user={}, target={}#{}, action={}",
                request.getId(), userId, targetType, targetId, action);
        return request.getId();
    }

    /**
     * 我的申请列表。
     */
    public PageResult<EditRequestVO> myRequests(String status, long page, long size) {
        Long userId = UserContext.require().getId();
        LambdaQueryWrapper<IsEditRequest> wrapper = Wrappers.<IsEditRequest>lambdaQuery()
                .eq(IsEditRequest::getUserId, userId)
                .eq(StringUtils.hasText(status), IsEditRequest::getStatus, status)
                .orderByDesc(IsEditRequest::getId);
        Page<IsEditRequest> result = requestMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result, toVO(Function.identity()));
    }

    /**
     * 待审核列表（管理员）。
     */
    public PageResult<EditRequestVO> pending(long page, long size) {
        LambdaQueryWrapper<IsEditRequest> wrapper = Wrappers.<IsEditRequest>lambdaQuery()
                .eq(IsEditRequest::getStatus, WikiDict.STATUS_PENDING)
                .orderByAsc(IsEditRequest::getId);
        Page<IsEditRequest> result = requestMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result, toVO(Function.identity()));
    }

    /**
     * 审核：通过则落库并写版本快照，驳回则只记状态并扣分。
     */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long requestId, ReviewRequest review) {
        Long reviewerId = UserContext.require().getId();
        IsEditRequest request = requestMapper.selectById(requestId);
        if (request == null) {
            throw BizException.notFound("申请不存在");
        }
        if (!WikiDict.STATUS_PENDING.equals(request.getStatus())) {
            throw BizException.conflict("该申请已被处理，请刷新列表");
        }

        String newStatus = review.isApproved() ? WikiDict.STATUS_APPROVED : WikiDict.STATUS_REJECTED;
        // 条件更新抢占申请单：两个管理员同时点“通过”时，只有一个人能成功
        int claimed = requestMapper.update(null, Wrappers.<IsEditRequest>lambdaUpdate()
                .eq(IsEditRequest::getId, requestId)
                .eq(IsEditRequest::getStatus, WikiDict.STATUS_PENDING)
                .set(IsEditRequest::getStatus, newStatus)
                .set(IsEditRequest::getReviewerId, reviewerId)
                .set(IsEditRequest::getReviewComment, review.getComment())
                .set(IsEditRequest::getReviewTime, LocalDateTime.now())
                .set(IsEditRequest::getUpdateTime, LocalDateTime.now()));
        if (claimed == 0) {
            throw BizException.conflict("该申请已被其他管理员处理");
        }

        if (review.isApproved()) {
            applyRequest(request);
            writeRevision(request);
            adjustProfile(request.getUserId(), true);
        } else {
            adjustProfile(request.getUserId(), false);
        }
    }

    /**
     * 某个目标的历史版本（按版本号倒序）。
     */
    public List<IsRevision> revisions(String targetType, Long targetId) {
        return revisionMapper.selectList(Wrappers.<IsRevision>lambdaQuery()
                .eq(IsRevision::getTargetType, targetType)
                .eq(IsRevision::getTargetId, targetId)
                .orderByDesc(IsRevision::getVersionNo));
    }

    // ------------------------------------------------------------------
    // 私有方法
    // ------------------------------------------------------------------

    /**
     * 把审核通过的申请真正写入主表。
     */
    private void applyRequest(IsEditRequest request) {
        boolean isRelic = WikiDict.TARGET_RELIC.equals(request.getTargetType());
        String action = request.getAction();

        if (WikiDict.ACTION_CREATE.equals(action)) {
            if (isRelic) {
                IsRelic relic = readJson(request.getAfterJson(), IsRelic.class);
                relic.setId(null);
                relic.setVersion(0);
                relic.setStatus(1);
                relic.setCreateBy(request.getUserId());
                relic.setUpdateBy(request.getUserId());
                relicMapper.insert(relic);
                request.setTargetId(relic.getId());
                request.setTargetName(relic.getName());
            } else {
                IsEvent event = readJson(request.getAfterJson(), IsEvent.class);
                event.setId(null);
                event.setVersion(0);
                event.setStatus(1);
                event.setCreateBy(request.getUserId());
                event.setUpdateBy(request.getUserId());
                eventMapper.insert(event);
                request.setTargetId(event.getId());
                request.setTargetName(event.getName());
            }
            // 回填 targetId，便于后续按目标查历史
            IsEditRequest patch = new IsEditRequest();
            patch.setId(request.getId());
            patch.setTargetId(request.getTargetId());
            patch.setTargetName(request.getTargetName());
            requestMapper.updateById(patch);
            return;
        }

        if (WikiDict.ACTION_DELETE.equals(action)) {
            if (isRelic) {
                relicMapper.deleteById(request.getTargetId());
            } else {
                eventMapper.deleteById(request.getTargetId());
            }
            return;
        }

        // UPDATE：以“当前库里的最新数据”为基准套用改动，而不是用申请时的旧快照，
        // 这样别人先改过的字段不会被这次提交悄悄覆盖回去。
        Map<String, Object> patch = readJson(request.getAfterJson(), new TypeReference<Map<String, Object>>() {
        });
        if (isRelic) {
            IsRelic current = relicMapper.selectById(request.getTargetId());
            if (current == null) {
                throw BizException.notFound("藏品已被删除，申请无法落库");
            }
            IsRelic merged = merge(current, patch, IsRelic.class);
            merged.setUpdateBy(request.getUserId());
            int rows = relicMapper.updateById(merged);
            if (rows == 0) {
                throw BizException.conflict("藏品已被他人修改，本条申请需重新提交");
            }
        } else {
            IsEvent current = eventMapper.selectById(request.getTargetId());
            if (current == null) {
                throw BizException.notFound("事件已被删除，申请无法落库");
            }
            IsEvent merged = merge(current, patch, IsEvent.class);
            merged.setUpdateBy(request.getUserId());
            int rows = eventMapper.updateById(merged);
            if (rows == 0) {
                throw BizException.conflict("事件已被他人修改，本条申请需重新提交");
            }
        }
    }

    /**
     * 写版本快照：版本号 = 该目标已有最大版本号 + 1。
     */
    private void writeRevision(IsEditRequest request) {
        String targetType = request.getTargetType();
        Long targetId = request.getTargetId();
        if (targetId == null) {
            return;
        }
        IsRevision last = revisionMapper.selectOne(Wrappers.<IsRevision>lambdaQuery()
                .eq(IsRevision::getTargetType, targetType)
                .eq(IsRevision::getTargetId, targetId)
                .orderByDesc(IsRevision::getVersionNo)
                .last("LIMIT 1"));
        int nextVersion = last == null ? 1 : last.getVersionNo() + 1;

        String snapshot;
        if (WikiDict.ACTION_DELETE.equals(request.getAction())) {
            snapshot = request.getBeforeJson();
        } else if (WikiDict.TARGET_RELIC.equals(targetType)) {
            snapshot = writeJson(relicMapper.selectById(targetId));
        } else {
            snapshot = writeJson(eventMapper.selectById(targetId));
        }

        IsRevision revision = new IsRevision();
        revision.setTargetType(targetType);
        revision.setTargetId(targetId);
        revision.setVersionNo(nextVersion);
        revision.setSnapshotJson(snapshot);
        revision.setChangeSummary(request.getAction() + " via request #" + request.getId());
        revision.setEditRequestId(request.getId());
        revision.setOperatorId(request.getUserId());
        revisionMapper.insert(revision);
    }

    /**
     * 更新贡献分与头衔。
     */
    private void adjustProfile(Long userId, boolean approved) {
        UserProfile profile = profileMapper.selectOne(
                Wrappers.<UserProfile>lambdaQuery().eq(UserProfile::getUserId, userId));
        if (profile == null) {
            profile = new UserProfile();
            profile.setUserId(userId);
            profile.setContributionScore(0);
            profile.setApprovedCount(0);
            profile.setRejectedCount(0);
            profileMapper.insert(profile);
        }
        if (approved) {
            profile.setApprovedCount(profile.getApprovedCount() + 1);
            profile.setContributionScore(profile.getContributionScore() + WikiDict.SCORE_PER_APPROVAL);
        } else {
            profile.setRejectedCount(profile.getRejectedCount() + 1);
            profile.setContributionScore(
                    Math.max(0, profile.getContributionScore() - WikiDict.SCORE_PER_REJECTION));
        }
        profile.setTitle(WikiDict.titleOf(profile.getContributionScore()));
        profileMapper.updateById(profile);
    }

    private EditRequestVO toVOFast(IsEditRequest request) {
        return toVO(Function.identity()).apply(request);
    }

    /**
     * 实体 → VO，并批量补齐提交人/审核人昵称（避免 N+1 查询）。
     */
    private Function<IsEditRequest, EditRequestVO> toVO(Function<IsEditRequest, IsEditRequest> mapper) {
        return request -> {
            EditRequestVO vo = new EditRequestVO();
            vo.setId(request.getId());
            vo.setUserId(request.getUserId());
            vo.setTargetType(request.getTargetType());
            vo.setTargetId(request.getTargetId());
            vo.setTargetName(request.getTargetName());
            vo.setAction(request.getAction());
            vo.setReason(request.getReason());
            vo.setStatus(request.getStatus());
            vo.setBeforeJson(request.getBeforeJson());
            vo.setAfterJson(request.getAfterJson());
            vo.setReviewerId(request.getReviewerId());
            vo.setReviewComment(request.getReviewComment());
            vo.setReviewTime(request.getReviewTime());
            vo.setCreateTime(request.getCreateTime());
            return vo;
        };
    }

    /**
     * 补充昵称：一次查出涉及的 user id 再映射，避免逐条查库。
     */
    private void fillNicknames(List<EditRequestVO> records) {
        Set<Long> ids = new java.util.HashSet<>();
        records.forEach(vo -> {
            ids.add(vo.getUserId());
            if (vo.getReviewerId() != null) {
                ids.add(vo.getReviewerId());
            }
        });
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, String> names = userMapper.selectByIds(ids).stream()
                .collect(Collectors.toMap(SysUser::getId,
                        u -> StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getUsername()));
        records.forEach(vo -> {
            vo.setUserNickname(names.get(vo.getUserId()));
            if (vo.getReviewerId() != null) {
                vo.setReviewerName(names.get(vo.getReviewerId()));
            }
        });
    }

    private <T> T merge(T current, Map<String, Object> patch, Class<T> type) {
        Map<String, Object> base = objectMapper.convertValue(current, new TypeReference<Map<String, Object>>() {
        });
        base.putAll(patch);
        return objectMapper.convertValue(base, type);
    }

    private String writeJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException("内容序列化失败: " + e.getMessage());
        }
    }

    private <T> T readJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new BizException("内容解析失败: " + e.getMessage());
        }
    }

    private <T> T readJson(String json, TypeReference<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception e) {
            throw new BizException("内容解析失败: " + e.getMessage());
        }
    }

    /**
     * 简单统计：返回各状态申请数，用于个人中心徽标。
     */
    public Map<String, Long> statOfMine() {
        Long userId = UserContext.require().getId();
        Map<String, Long> result = new HashMap<>();
        for (String status : List.of(WikiDict.STATUS_PENDING, WikiDict.STATUS_APPROVED, WikiDict.STATUS_REJECTED)) {
            result.put(status, requestMapper.selectCount(Wrappers.<IsEditRequest>lambdaQuery()
                    .eq(IsEditRequest::getUserId, userId)
                    .eq(IsEditRequest::getStatus, status)));
        }
        return result;
    }
}
