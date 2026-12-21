package com.company.autoplatform.testmanagement;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.bug.BugEntity;
import com.company.autoplatform.bug.BugMapper;
import com.company.autoplatform.casecenter.CaseEntity;
import com.company.autoplatform.casecenter.CaseMapper;
import com.company.autoplatform.user.UserEntity;
import com.company.autoplatform.user.UserMapper;
import com.company.autoplatform.workspace.WorkspaceEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;


/**
 * Response assembly helpers for {@link TestPlanService}.
 */
@Component
public class TestPlanResponseAssembler {

    private final TestPlanRequirementMapper planRequirementMapper;
    private final TestPlanCaseMapper planCaseMapper;
    private final TestPlanCaseRequirementMapper planCaseRequirementMapper;
    private final TestRequirementMapper requirementMapper;
    private final TestRequirementCaseMapper requirementCaseMapper;
    private final TestVersionMapper versionMapper;
    private final CaseMapper caseMapper;
    private final BugMapper bugMapper;
    private final TestPlanReportMapper reportMapper;
    private final UserMapper userMapper;

    public TestPlanResponseAssembler(
            TestPlanRequirementMapper planRequirementMapper,
            TestPlanCaseMapper planCaseMapper,
            TestPlanCaseRequirementMapper planCaseRequirementMapper,
            TestRequirementMapper requirementMapper,
            TestRequirementCaseMapper requirementCaseMapper,
            TestVersionMapper versionMapper,
            CaseMapper caseMapper,
            BugMapper bugMapper,
            TestPlanReportMapper reportMapper,
            UserMapper userMapper
    ) {
        this.planRequirementMapper = planRequirementMapper;
        this.planCaseMapper = planCaseMapper;
        this.planCaseRequirementMapper = planCaseRequirementMapper;
        this.requirementMapper = requirementMapper;
        this.requirementCaseMapper = requirementCaseMapper;
        this.versionMapper = versionMapper;
        this.caseMapper = caseMapper;
        this.bugMapper = bugMapper;
        this.reportMapper = reportMapper;
        this.userMapper = userMapper;
    }

List<TestPlanResponse> assemble(List<TestPlanEntity> plans, Map<Long, WorkspaceEntity> workspaceMap) {
    if (plans.isEmpty()) return List.of();
    List<Long> planIds = plans.stream().map(TestPlanEntity::getId).toList();
    List<Long> versionIds = plans.stream().map(TestPlanEntity::getVersionId).filter(Objects::nonNull).distinct().toList();
    Map<Long, TestVersionEntity> versions = versionIds.isEmpty() ? Map.of() : versionMapper.selectBatchIds(versionIds).stream().collect(Collectors.toMap(TestVersionEntity::getId, Function.identity()));
    Map<Long, UserEntity> users = loadUsers(plans.stream().map(TestPlanEntity::getOwnerId).filter(Objects::nonNull).toList());
    List<TestPlanRequirementEntity> planRequirements = planRequirementMapper.selectList(new LambdaQueryWrapper<TestPlanRequirementEntity>().in(TestPlanRequirementEntity::getPlanId, planIds));
    Map<Long, List<TestPlanRequirementEntity>> requirementsByPlan = planRequirements.stream().collect(Collectors.groupingBy(TestPlanRequirementEntity::getPlanId));
    List<Long> requirementIds = planRequirements.stream().map(TestPlanRequirementEntity::getRequirementId).filter(Objects::nonNull).distinct().toList();
    Map<Long, TestRequirementEntity> requirements = requirementsByIds(requirementIds).stream().collect(Collectors.toMap(TestRequirementEntity::getId, Function.identity()));
    Map<Long, RequirementReviewStatus> requirementReviewStatuses = loadRequirementReviewStatuses(requirementIds);
    List<TestPlanCaseEntity> cases = planCaseMapper.selectList(new LambdaQueryWrapper<TestPlanCaseEntity>().in(TestPlanCaseEntity::getPlanId, planIds));
    Map<Long, List<TestPlanCaseEntity>> casesByPlan = cases.stream().collect(Collectors.groupingBy(TestPlanCaseEntity::getPlanId));
    List<TestPlanCaseRequirementEntity> caseRequirementLinks = cases.isEmpty() ? List.of() : planCaseRequirementMapper.selectList(new LambdaQueryWrapper<TestPlanCaseRequirementEntity>().in(TestPlanCaseRequirementEntity::getPlanCaseId, cases.stream().map(TestPlanCaseEntity::getId).toList()));
    Map<Long, List<TestPlanCaseRequirementEntity>> caseRequirements = caseRequirementLinks.stream().collect(Collectors.groupingBy(TestPlanCaseRequirementEntity::getPlanCaseId));
    Map<Long, Long> passedCasesByRequirement = countPassedCasesByRequirement(caseRequirementLinks, cases);
    Map<Long, CaseEntity> sourceCases = loadCases(cases.stream().map(TestPlanCaseEntity::getSourceCaseId).toList());
    List<BugEntity> planDefects = bugMapper.selectList(new LambdaQueryWrapper<BugEntity>().in(BugEntity::getTestPlanId, planIds));
    Map<Long, Long> defectCounts = planDefects.stream().filter(item -> item.getTestPlanCaseId() != null).collect(Collectors.groupingBy(BugEntity::getTestPlanCaseId, Collectors.counting()));
    Map<Long, Long> planDefectCounts = planDefects.stream().filter(item -> item.getTestPlanId() != null).collect(Collectors.groupingBy(BugEntity::getTestPlanId, Collectors.counting()));
    Map<Long, Long> p0DefectCounts = planDefects.stream().filter(item -> item.getTestPlanId() != null && "P0".equals(item.getPriority()) && !List.of("CLOSED", "REJECTED").contains(item.getStatus())).collect(Collectors.groupingBy(BugEntity::getTestPlanId, Collectors.counting()));
    Map<Long, Long> p1DefectCounts = planDefects.stream().filter(item -> item.getTestPlanId() != null && "P1".equals(item.getPriority()) && !List.of("CLOSED", "REJECTED").contains(item.getStatus())).collect(Collectors.groupingBy(BugEntity::getTestPlanId, Collectors.counting()));
    List<Long> caseUserIds = cases.stream().flatMap(item -> java.util.stream.Stream.of(item.getAssigneeId(), item.getExecutedBy())).filter(Objects::nonNull).toList();
    users.putAll(loadUsers(caseUserIds));
    Map<Long, TestPlanReportEntity> reports = reportMapper.selectList(new LambdaQueryWrapper<TestPlanReportEntity>().in(TestPlanReportEntity::getPlanId, planIds)).stream().collect(Collectors.toMap(TestPlanReportEntity::getPlanId, Function.identity()));
    return plans.stream().map(plan -> {
        List<TestPlanCaseEntity> planCases = casesByPlan.getOrDefault(plan.getId(), List.of());
        long executed = planCases.stream().filter(item -> item.getExecutionStatus() != PlanCaseExecutionStatus.PENDING).count();
        long passed = planCases.stream().filter(item -> item.getExecutionStatus() == PlanCaseExecutionStatus.PASSED).count();
        WorkspaceEntity workspace = workspaceMap.get(plan.getWorkspaceId());
        UserEntity owner = users.get(plan.getOwnerId());
        List<TestPlanRequirementItem> reqItems = requirementsByPlan.getOrDefault(plan.getId(), List.of()).stream().map(link -> {
            TestRequirementEntity req = requirements.get(link.getRequirementId());
            long passedCases = passedCasesByRequirement.getOrDefault(link.getRequirementId(), 0L);
            return new TestPlanRequirementItem(link.getRequirementId(), req == null ? null : req.getRequirementNo(), req == null ? null : req.getTitle(), req == null ? null : req.getPriority(), requirementReviewStatuses.getOrDefault(link.getRequirementId(), RequirementReviewStatus.PENDING), passedCases);
        }).toList();
        List<TestPlanCaseItem> caseItems = planCases.stream().sorted(Comparator.comparing(TestPlanCaseEntity::getSortOrder, Comparator.nullsLast(Integer::compareTo))).map(item -> {
            CaseEntity source = sourceCases.get(item.getSourceCaseId()); UserEntity assignee = users.get(item.getAssigneeId()); UserEntity executor = users.get(item.getExecutedBy());
            return new TestPlanCaseItem(item.getId(), item.getSourceCaseId(), item.getOriginType(), item.getSnapshotCaseNo(), item.getSnapshotTitle(), item.getSnapshotModule(), item.getSnapshotPriority(), item.getSnapshotPrecondition(), item.getSnapshotSteps(), item.getSnapshotExpectedResult(), Boolean.TRUE.equals(item.getAddedAfterStart()), item.getAssigneeId(), assignee == null ? null : assignee.getDisplayName(), item.getExecutionStatus(), item.getExecutionNote(), item.getExecutedBy(), executor == null ? null : executor.getDisplayName(), item.getExecutedAt(), caseRequirements.getOrDefault(item.getId(), List.of()).stream().map(TestPlanCaseRequirementEntity::getRequirementId).toList(), defectCounts.getOrDefault(item.getId(), 0L), item.getLockVersion());
        }).toList();
        return new TestPlanResponse(plan.getId(), plan.getPlanNo(), plan.getPurpose(), plan.getPlanType(), plan.getStatus(), plan.getVersionId(), plan.getVersionId() == null ? null : versions.get(plan.getVersionId()) == null ? null : versions.get(plan.getVersionId()).getName(), plan.getName(), plan.getOwnerId(), owner == null ? null : owner.getDisplayName(), plan.getStartDate(), plan.getEndDate(), plan.getGoal(), plan.getMinExecuteRate(), plan.getMinPassRate(), Boolean.TRUE.equals(plan.getAllowP0()), plan.getMaxP1(), Boolean.TRUE.equals(plan.getAutoReport()), Boolean.TRUE.equals(plan.getOwnerConfirmRequired()), requirementsByPlan.getOrDefault(plan.getId(), List.of()).size(), planCases.size(), executed, passed, rate(executed, planCases.size()), rate(passed, executed), planDefectCounts.getOrDefault(plan.getId(), 0L), p0DefectCounts.getOrDefault(plan.getId(), 0L), p1DefectCounts.getOrDefault(plan.getId(), 0L), plan.getLockVersion(), workspace == null ? null : workspace.getWorkspaceCode(), workspace == null ? null : workspace.getWorkspaceName(), plan.getSnapshotFrozenAt(), plan.getStartedAt(), plan.getCompletedAt(), plan.getCancelledAt(), plan.getCancelReason(), reqItems, caseItems, reports.containsKey(plan.getId()) ? toReportResponse(reports.get(plan.getId())) : null, plan.getCreatedAt(), plan.getUpdatedAt());
    }).toList();
}

Map<Long, RequirementReviewStatus> loadRequirementReviewStatuses(Collection<Long> requirementIds) {
    if (requirementIds.isEmpty()) return Map.of();
    List<TestRequirementCaseEntity> relations = requirementCaseMapper.selectList(new LambdaQueryWrapper<TestRequirementCaseEntity>()
            .in(TestRequirementCaseEntity::getRequirementId, requirementIds));
    Map<Long, List<TestRequirementCaseEntity>> relationsByRequirement = relations.stream()
            .collect(Collectors.groupingBy(TestRequirementCaseEntity::getRequirementId));
    if (relations.isEmpty()) {
        return requirementIds.stream().collect(Collectors.toMap(Function.identity(), id -> RequirementReviewStatus.PENDING));
    }
    List<Long> caseIds = relations.stream()
                    .map(TestRequirementCaseEntity::getCaseId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
    Map<Long, CaseEntity> cases = caseIds.isEmpty() ? Map.of() : caseMapper.selectBatchIds(caseIds).stream()
            .collect(Collectors.toMap(CaseEntity::getId, Function.identity()));
    Map<Long, RequirementReviewStatus> statuses = new HashMap<>();
    requirementIds.forEach(id -> {
        List<TestRequirementCaseEntity> requirementRelations = relationsByRequirement.getOrDefault(id, List.of());
        RequirementReviewStatus status = requirementRelations.isEmpty()
                ? RequirementReviewStatus.PENDING
                : requirementRelations.stream().anyMatch(relation -> caseReviewStatus(cases.get(relation.getCaseId())) == RequirementReviewStatus.REJECTED)
                        ? RequirementReviewStatus.REJECTED
                        : requirementRelations.stream().anyMatch(relation -> caseReviewStatus(cases.get(relation.getCaseId())) != RequirementReviewStatus.PASSED)
                                ? RequirementReviewStatus.REVIEWING
                                : RequirementReviewStatus.PASSED;
        statuses.put(id, status);
    });
    return statuses;
}

Map<Long, Long> countPassedCasesByRequirement(
        List<TestPlanCaseRequirementEntity> links,
        List<TestPlanCaseEntity> cases
) {
    if (links.isEmpty() || cases.isEmpty()) return Map.of();
    Set<Long> passedPlanCaseIds = cases.stream()
            .filter(item -> item.getExecutionStatus() == PlanCaseExecutionStatus.PASSED)
            .map(TestPlanCaseEntity::getId)
            .collect(Collectors.toSet());
    return links.stream()
            .filter(link -> link.getRequirementId() != null && passedPlanCaseIds.contains(link.getPlanCaseId()))
            .collect(Collectors.groupingBy(TestPlanCaseRequirementEntity::getRequirementId, Collectors.counting()));
}

RequirementReviewStatus caseReviewStatus(CaseEntity testCase) {
    if (testCase == null || testCase.getReviewStatus() == null) return RequirementReviewStatus.PENDING;
    return switch (testCase.getReviewStatus().trim().toUpperCase(Locale.ROOT)) {
        case "PASSED", "APPROVED" -> RequirementReviewStatus.PASSED;
        case "REJECTED", "NOT_RECOMMENDED" -> RequirementReviewStatus.REJECTED;
        case "REVIEWING", "RUNNING" -> RequirementReviewStatus.REVIEWING;
        default -> RequirementReviewStatus.PENDING;
    };
}

TestPlanReportResponse toReportResponse(TestPlanReportEntity report) {
    UserEntity signer = report.getSignedBy() == null ? null : userMapper.selectById(report.getSignedBy());
    return new TestPlanReportResponse(report.getId(), report.getPlanId(), report.getStatus(), report.getContentSnapshotJson(), report.getGeneratedAt(), report.getSignedBy(), signer == null ? null : signer.getDisplayName(), report.getSignedAt(), report.getLockVersion());
}

TestPlanExecutionAttachmentResponse toExecutionAttachmentResponse(TestPlanExecutionAttachmentEntity attachment) {
    return new TestPlanExecutionAttachmentResponse(
            attachment.getId(), attachment.getFileName(), attachment.getContentType(), attachment.getFileSize(),
            "/api/test-management/plans/" + attachment.getPlanId() + "/cases/" + attachment.getPlanCaseId() + "/evidence/" + attachment.getId() + "/download",
            attachment.getCreatedAt());
}

List<Long> distinct(Collection<Long> ids) { return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList(); }

Map<Long, UserEntity> loadUsers(Collection<Long> ids) { List<Long> distinct = distinct(ids); if (distinct.isEmpty()) return new HashMap<>(); return userMapper.selectBatchIds(distinct).stream().collect(Collectors.toMap(UserEntity::getId, Function.identity())); }

Map<Long, CaseEntity> loadCases(Collection<Long> ids) {
    List<Long> distinct = distinct(ids); if (distinct.isEmpty()) return Map.of();
    return caseMapper.selectBatchIds(distinct).stream().collect(Collectors.toMap(CaseEntity::getId, Function.identity()));
}

List<TestRequirementEntity> requirementsByIds(Collection<Long> ids) {
    List<Long> distinct = distinct(ids);
    if (distinct.isEmpty()) return List.of();
    return requirementMapper.selectBatchIds(distinct);
}

BigDecimal rate(long numerator, long denominator) { return denominator <= 0 ? BigDecimal.ZERO : BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP); }
}
