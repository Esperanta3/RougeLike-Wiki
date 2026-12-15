package com.arknights.wiki.service;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.PageResult;
import com.arknights.wiki.common.WikiDict;
import com.arknights.wiki.dto.EditRequestSubmit;
import com.arknights.wiki.dto.EditRequestVO;
import com.arknights.wiki.dto.ReviewRequest;
import com.arknights.wiki.entity.IsToken;
import com.arknights.wiki.entity.IsEditRequest;
import com.arknights.wiki.entity.IsEvent;
import com.arknights.wiki.entity.IsModifier;
import com.arknights.wiki.entity.IsModifierStage;
import com.arknights.wiki.entity.IsRelic;
import com.arknights.wiki.entity.IsRevision;
import com.arknights.wiki.entity.SysUser;
import com.arknights.wiki.entity.UserProfile;
import com.arknights.wiki.mapper.IsTokenMapper;
import com.arknights.wiki.mapper.IsEditRequestMapper;
import com.arknights.wiki.mapper.IsEventMapper;
import com.arknights.wiki.mapper.IsModifierMapper;
import com.arknights.wiki.mapper.IsModifierStageMapper;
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

    private static final Set<String> TARGET_TYPES =
            Set.of(WikiDict.TARGET_RELIC, WikiDict.TARGET_EVENT, WikiDict.TARGET_COIN,
                    WikiDict.TARGET_PART, WikiDict.TARGET_MODIFIER);
    private static final Set<String> ACTIONS =
            Set.of(WikiDict.ACTION_CREATE, WikiDict.ACTION_UPDATE, WikiDict.ACTION_DELETE);

    private final IsEditRequestMapper requestMapper;
    private final IsRelicMapper relicMapper;
    private final IsEventMapper eventMapper;
    private final IsTokenMapper tokenMapper;
    private final IsModifierMapper modifierMapper;
    private final IsModifierStageMapper modifierStageMapper;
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
            TargetSnapshot snapshot = loadTarget(targetType, targetId);
            beforeJson = snapshot.json();
            targetName = snapshot.name();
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
        PageResult<EditRequestVO> pageResult = PageResult.of(result, this::toVO);
        fillNicknames(pageResult.getRecords());
        return pageResult;
    }

    /**
     * 待审核列表（管理员）。
     */
    public PageResult<EditRequestVO> pending(long page, long size) {
        LambdaQueryWrapper<IsEditRequest> wrapper = Wrappers.<IsEditRequest>lambdaQuery()
                .eq(IsEditRequest::getStatus, WikiDict.STATUS_PENDING)
                .orderByAsc(IsEditRequest::getId);
        Page<IsEditRequest> result = requestMapper.selectPage(new Page<>(page, size), wrapper);
        PageResult<EditRequestVO> pageResult = PageResult.of(result, this::toVO);
        fillNicknames(pageResult.getRecords());
        return pageResult;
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
        String targetType = request.getTargetType();
        String action = request.getAction();

        if (WikiDict.ACTION_CREATE.equals(action)) {
            Long newId;
            if (WikiDict.TARGET_RELIC.equals(targetType)) {
                IsRelic relic = readJson(request.getAfterJson(), IsRelic.class);
                relic.setId(null);
                relic.setVersion(0);
                relic.setStatus(1);
                relic.setCreateBy(request.getUserId());
                relic.setUpdateBy(request.getUserId());
                relicMapper.insert(relic);
                newId = relic.getId();
                request.setTargetName(relic.getName());
            } else if (isTokenType(targetType)) {
                IsToken token = readJson(request.getAfterJson(), IsToken.class);
                token.setId(null);
                token.setVersion(0);
                token.setStatus(1);
                token.setCreateBy(request.getUserId());
                token.setUpdateBy(request.getUserId());
                tokenMapper.insert(token);
                newId = token.getId();
                request.setTargetName(token.getName());
            } else if (isModifierType(targetType)) {
                IsModifier modifier = readJson(request.getAfterJson(), IsModifier.class);
                modifier.setId(null);
                modifier.setVersion(0);
                modifier.setStatus(1);
                modifier.setCreateBy(request.getUserId());
                modifier.setUpdateBy(request.getUserId());
                modifierMapper.insert(modifier);
                replaceModifierStages(modifier.getId(), modifier.getStages());
                newId = modifier.getId();
                request.setTargetName(modifier.getName());
            } else {
                IsEvent event = readJson(request.getAfterJson(), IsEvent.class);
                event.setId(null);
                event.setVersion(0);
                event.setStatus(1);
                event.setCreateBy(request.getUserId());
                event.setUpdateBy(request.getUserId());
                eventMapper.insert(event);
                newId = event.getId();
                request.setTargetName(event.getName());
            }
            // 回填 targetId，便于后续按目标查历史
            request.setTargetId(newId);
            IsEditRequest patch = new IsEditRequest();
            patch.setId(request.getId());
            patch.setTargetId(newId);
            patch.setTargetName(request.getTargetName());
            requestMapper.updateById(patch);
            return;
        }

        if (WikiDict.ACTION_DELETE.equals(action)) {
            if (WikiDict.TARGET_RELIC.equals(targetType)) {
                relicMapper.deleteById(request.getTargetId());
            } else if (isTokenType(targetType)) {
                tokenMapper.deleteById(request.getTargetId());
            } else if (isModifierType(targetType)) {
                modifierMapper.deleteById(request.getTargetId());
                modifierStageMapper.delete(Wrappers.<IsModifierStage>lambdaQuery()
                        .eq(IsModifierStage::getModifierId, request.getTargetId()));
            } else {
                eventMapper.deleteById(request.getTargetId());
            }
            return;
        }

        // UPDATE：以“当前库里的最新数据”为基准套用改动，而不是用申请时的旧快照，
        // 这样别人先改过的字段不会被这次提交悄悄覆盖回去。
        Map<String, Object> patch = readJson(request.getAfterJson(), new TypeReference<Map<String, Object>>() {
        });
        if (WikiDict.TARGET_RELIC.equals(targetType)) {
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
        } else if (isTokenType(targetType)) {
            IsToken current = tokenMapper.selectById(request.getTargetId());
            if (current == null) {
                throw BizException.notFound("该条目已被删除，申请无法落库");
            }
            IsToken merged = merge(current, patch, IsToken.class);
            merged.setUpdateBy(request.getUserId());
            int rows = tokenMapper.updateById(merged);
            if (rows == 0) {
                throw BizException.conflict("该条目已被他人修改，本条申请需重新提交");
            }
        } else if (isModifierType(targetType)) {
            IsModifier current = modifierMapper.selectById(request.getTargetId());
            if (current == null) {
                throw BizException.notFound("词条已被删除，申请无法落库");
            }
            IsModifier merged = merge(current, patch, IsModifier.class);
            merged.setUpdateBy(request.getUserId());
            int rows = modifierMapper.updateById(merged);
            if (rows == 0) {
                throw BizException.conflict("词条已被他人修改，本条申请需重新提交");
            }
            // 阶段列表整体替换（delete+insert），阶段顺序由提交的数组顺序决定
            if (merged.getStages() != null) {
                replaceModifierStages(merged.getId(), merged.getStages());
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
     * 读取目标当前快照。before 一律由服务端生成，不接受前端传入。
     */
    private TargetSnapshot loadTarget(String targetType, Long targetId) {
        if (WikiDict.TARGET_RELIC.equals(targetType)) {
            IsRelic relic = relicMapper.selectById(targetId);
            if (relic == null) {
                throw BizException.notFound("要修改的藏品不存在");
            }
            return new TargetSnapshot(relic.getName(), writeJson(relic));
        }
        if (isTokenType(targetType)) {
            IsToken coin = tokenMapper.selectById(targetId);
            if (coin == null) {
                throw BizException.notFound("要修改的通宝不存在");
            }
            return new TargetSnapshot(coin.getName(), writeJson(coin));
        }
        if (isModifierType(targetType)) {
            IsModifier modifier = loadModifierWithStages(targetId);
            if (modifier == null) {
                throw BizException.notFound("要修改的词条不存在");
            }
            return new TargetSnapshot(modifier.getName(), writeJson(modifier));
        }
        IsEvent event = eventMapper.selectById(targetId);
        if (event == null) {
            throw BizException.notFound("要修改的事件不存在");
        }
        return new TargetSnapshot(event.getName(), writeJson(event));
    }

    /** 目标当前快照：名称 + 完整 JSON。 */
    private record TargetSnapshot(String name, String json) {
    }

    /** 通宝与零件共用 is_token 表，审核逻辑也共用一套。 */
    private static boolean isTokenType(String targetType) {
        return WikiDict.TARGET_COIN.equals(targetType) || WikiDict.TARGET_PART.equals(targetType);
    }

    /** 环境词条（乌托邦/实托邦/岁时）共用 is_modifier 表。 */
    private static boolean isModifierType(String targetType) {
        return WikiDict.TARGET_MODIFIER.equals(targetType);
    }

    /** 读取词条及其阶段效果，用于生成 before/after 快照。 */
    private IsModifier loadModifierWithStages(Long modifierId) {
        IsModifier modifier = modifierMapper.selectById(modifierId);
        if (modifier == null) {
            return null;
        }
        modifier.setStages(modifierStageMapper.selectList(Wrappers.<IsModifierStage>lambdaQuery()
                .eq(IsModifierStage::getModifierId, modifierId)
                .orderByAsc(IsModifierStage::getStageOrder)));
        return modifier;
    }

    /**
     * 整体替换阶段列表：先删后插，顺序按数组顺序重排，避免 stage_order 唯一键冲突。
     */
    private void replaceModifierStages(Long modifierId, List<IsModifierStage> stages) {
        modifierStageMapper.delete(Wrappers.<IsModifierStage>lambdaQuery()
                .eq(IsModifierStage::getModifierId, modifierId));
        if (stages == null) {
            return;
        }
        int order = 0;
        for (IsModifierStage stage : stages) {
            order += 1;
            stage.setId(null);
            stage.setModifierId(modifierId);
            stage.setStageOrder(order);
            modifierStageMapper.insert(stage);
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
        } else if (isTokenType(targetType)) {
            snapshot = writeJson(tokenMapper.selectById(targetId));
        } else if (isModifierType(targetType)) {
            snapshot = writeJson(loadModifierWithStages(targetId));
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

    /**
     * 实体 → VO。昵称由 {@link #fillNicknames(List)} 批量补齐，这里只做字段搬运。
     */
    private EditRequestVO toVO(IsEditRequest request) {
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

