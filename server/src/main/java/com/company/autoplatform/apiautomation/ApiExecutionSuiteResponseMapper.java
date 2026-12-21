package com.company.autoplatform.apiautomation;

import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceService;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.company.autoplatform.apiautomation.ApiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.apiautomation.ApiAutomationModels.*;

/**
 * Response mapping helpers for {@link ApiExecutionSuiteDomainService}.
 */
@Component
public class ApiExecutionSuiteResponseMapper {

    private final WorkspaceService workspaceService;
    private final ApiExecutionSuiteModuleMapper suiteModuleMapper;

    public ApiExecutionSuiteResponseMapper(WorkspaceService workspaceService, ApiExecutionSuiteModuleMapper suiteModuleMapper) {
        this.workspaceService = workspaceService;
        this.suiteModuleMapper = suiteModuleMapper;
    }

    List<ApiExecutionSuiteModuleItem> buildSuiteModuleTree(
            List<ApiExecutionSuiteModuleEntity> modules,
            Map<Long, Long> counts,
            Long parentId
    ) {
        return modules.stream()
                .filter(module -> parentId == null ? module.getParentId() == null : parentId.equals(module.getParentId()))
                .map(module -> {
                    List<ApiExecutionSuiteModuleItem> children = buildSuiteModuleTree(modules, counts, module.getId());
                    return toSuiteModuleItem(module, counts.getOrDefault(module.getId(), 0L), children);
                })
                .toList();
    }

    ApiExecutionSuiteModuleItem toSuiteModuleItem(
            ApiExecutionSuiteModuleEntity entity,
            Long suiteCount,
            List<ApiExecutionSuiteModuleItem> children
    ) {
        WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
        return new ApiExecutionSuiteModuleItem(
                entity.getId(),
                workspace.getWorkspaceCode(),
                workspace.getWorkspaceName(),
                entity.getParentId(),
                entity.getModuleName(),
                entity.getSortOrder(),
                suiteCount,
                children
        );
    }

    ApiExecutionSuiteItem toSuiteItem(
            ApiExecutionSuiteEntity entity,
            Long itemCount,
            Map<Long, ApiExecutionSuiteModuleEntity> modules
    ) {
        WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
        ApiExecutionSuiteModuleEntity module = entity.getModuleId() == null ? null : modules.get(entity.getModuleId());
        return new ApiExecutionSuiteItem(
                entity.getId(),
                workspace.getWorkspaceCode(),
                workspace.getWorkspaceName(),
                entity.getModuleId(),
                module == null ? null : module.getModuleName(),
                entity.getSuiteName(),
                entity.getPriority(),
                entity.getStatus(),
                entity.getDescription(),
                entity.getEnvironmentId(),
                entity.getVariableSetId(),
                entity.getMockApplicationId(),
                entity.getMockReleaseId(),
                entity.getRunMode(),
                entity.getRunOn(),
                entity.getNotifyEnabled(),
                entity.getContinueOnFailure(),
                entity.getGlobalTimeoutMs(),
                entity.getStepFailureRetryCount(),
                entity.getDefaultStepWaitMs(),
                entity.getScheduleEnabled(),
                entity.getCronExpression(),
                entity.getBranchName(),
                entity.getTriggerSource(),
                entity.getBranchNote(),
                Boolean.TRUE.equals(entity.getDataDrivenEnabled()),
                entity.getDataFileId(),
                entity.getDataFileNameSnapshot(),
                entity.getCaseDescColumn(),
                entity.getDataFailureStrategy(),
                entity.getLastRunResult(),
                entity.getLastRunAt(),
                entity.getUpdatedAt(),
                itemCount
        );
    }

    ApiExecutionSuiteDetail toSuiteDetail(ApiExecutionSuiteEntity entity) {
        WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
        ApiExecutionSuiteModuleEntity module = entity.getModuleId() == null ? null : suiteModuleMapper.selectById(entity.getModuleId());
        return new ApiExecutionSuiteDetail(
                entity.getId(),
                workspace.getWorkspaceCode(),
                workspace.getWorkspaceName(),
                entity.getModuleId(),
                module == null ? null : module.getModuleName(),
                entity.getSuiteName(),
                entity.getPriority(),
                entity.getStatus(),
                entity.getDescription(),
                entity.getEnvironmentId(),
                entity.getVariableSetId(),
                entity.getMockApplicationId(),
                entity.getMockReleaseId(),
                entity.getRunMode(),
                entity.getRunOn(),
                entity.getNotifyEnabled(),
                entity.getContinueOnFailure(),
                entity.getGlobalTimeoutMs(),
                entity.getStepFailureRetryCount(),
                entity.getDefaultStepWaitMs(),
                entity.getScheduleEnabled(),
                entity.getCronExpression(),
                entity.getBranchName(),
                entity.getTriggerSource(),
                entity.getBranchNote(),
                Boolean.TRUE.equals(entity.getDataDrivenEnabled()),
                entity.getDataFileId(),
                entity.getDataFileNameSnapshot(),
                entity.getCaseDescColumn(),
                entity.getDataFailureStrategy(),
                entity.getLastRunResult(),
                entity.getLastRunAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    ApiExecutionSuiteItemDetail toSuiteItemDetail(ApiExecutionSuiteItemEntity entity) {
        return new ApiExecutionSuiteItemDetail(
                entity.getId(),
                entity.getSuiteId(),
                entity.getItemType(),
                entity.getItemId(),
                entity.getItemNameSnapshot(),
                entity.getSortOrder(),
                entity.getEnabled(),
                entity.getDescription(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    ApiExecutionSuiteRunHistoryItem toSuiteRunHistoryItem(ApiExecutionSuiteRunHistoryEntity entity) {
        WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
        return new ApiExecutionSuiteRunHistoryItem(
                entity.getId(),
                workspace.getWorkspaceCode(),
               workspace.getWorkspaceName(),
               entity.getSuiteId(),
               entity.getSuiteName(),
               entity.getModuleId(),
               entity.getModuleName(),
               entity.getPriority(),
               entity.getReportId(),
               entity.getResult(),
               entity.getFailureSummary(),
               entity.getTotalCount(),
               entity.getSuccessCount(),
                entity.getFailedCount(),
                entity.getSkippedCount(),
               entity.getDurationMs(),
               entity.getEnvironmentId(),
               entity.getVariableSetId(),
               entity.getRunMode(),
               entity.getRunOn(),
               entity.getContinueOnFailure(),
               entity.getGlobalTimeoutMs(),
               entity.getStepFailureRetryCount(),
               entity.getDefaultStepWaitMs(),
               entity.getDataDrivenEnabled(),
               entity.getDataFileId(),
               entity.getDataFileName(),
               entity.getDataRowCount(),
               entity.getBranchName(),
               entity.getTriggerSource(),
               entity.getOperatorId(),
               entity.getOperatorName(),
               entity.getCreatedAt()
       );
    }

    ApiExecutionSuiteRunHistoryDetail toSuiteRunHistoryDetail(ApiExecutionSuiteRunHistoryEntity entity) {
        WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
        List<ApiRunStepResultResponse> stepResults = ApiAutomationJsonSupport.readList(
                entity.getDetailJson(),
                new com.fasterxml.jackson.core.type.TypeReference<>() {
                },
                List.of()
        );
        List<ApiExecutionSuiteRunItemSnapshot> itemSnapshots = ApiAutomationJsonSupport.readList(
                entity.getItemSnapshotJson(),
                new com.fasterxml.jackson.core.type.TypeReference<>() {
                },
                List.of()
        );
        return new ApiExecutionSuiteRunHistoryDetail(
                entity.getId(),
                workspace.getWorkspaceCode(),
                workspace.getWorkspaceName(),
                entity.getSuiteId(),
                entity.getSuiteName(),
                entity.getModuleId(),
                entity.getModuleName(),
                entity.getPriority(),
                entity.getReportId(),
                entity.getResult(),
                entity.getFailureSummary(),
                entity.getTotalCount(),
                entity.getSuccessCount(),
                entity.getFailedCount(),
                entity.getSkippedCount(),
                entity.getDurationMs(),
                entity.getEnvironmentId(),
                entity.getVariableSetId(),
                entity.getRunMode(),
                entity.getRunOn(),
                entity.getContinueOnFailure(),
               entity.getGlobalTimeoutMs(),
               entity.getStepFailureRetryCount(),
               entity.getDefaultStepWaitMs(),
                entity.getDataDrivenEnabled(),
                entity.getDataFileId(),
                entity.getDataFileName(),
                entity.getDataRowCount(),
                entity.getBranchName(),
                entity.getTriggerSource(),
                entity.getOperatorId(),
                entity.getOperatorName(),
                entity.getCreatedAt(),
                entity.getContextSnapshotJson(),
                readSuiteDataIterations(entity.getDataIterationJson()),
                itemSnapshots,
                stepResults
        );
    }

    ApiExecutionSuiteRunItemSnapshot toSuiteRunItemSnapshot(ApiExecutionSuiteItemEntity item, ApiRunResponse itemRun) {
        List<ApiRunStepResultResponse> steps = itemRun.stepResults() == null ? List.of() : itemRun.stepResults();
        long durationMs = steps.stream()
                .map(ApiRunStepResultResponse::durationMs)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();
        return new ApiExecutionSuiteRunItemSnapshot(
                item.getId(),
                item.getItemId(),
                item.getItemType(),
                item.getItemNameSnapshot(),
                item.getSortOrder(),
                item.getEnabled(),
                itemRun.result(),
                steps.size(),
                durationMs,
                itemRun.failureSummary()
        );
    }

    List<ApiRunStepResultResponse> decorateSuiteStepResults(
            List<ApiRunStepResultResponse> responses,
            ApiExecutionSuiteItemEntity item,
            ApiDataFileDomainService.ApiDataFileRuntimeRow dataRow
    ) {
        if (responses == null || responses.isEmpty()) {
            return List.of();
        }
        String prefix = dataRow == null ? "" : "[Row " + dataRow.rowIndex()
                + (blankToNull(dataRow.caseDesc()) == null ? "" : " " + dataRow.caseDesc())
                + "] ";
        List<ApiRunStepResultResponse> next = new ArrayList<>();
        for (ApiRunStepResultResponse response : responses) {
            next.add(new ApiRunStepResultResponse(
                    response.id(),
                    response.reportId(),
                    response.stepOrder(),
                    prefix + response.stepName(),
                    response.stepKind(),
                    response.stepKey(),
                    response.parentStepKey(),
                    response.depth(),
                    response.definitionId(),
                    item.getId(),
                    item.getSortOrder(),
                    response.success(),
                    response.durationMs(),
                    response.request(),
                    response.response(),
                    response.assertionResults(),
                    response.extractionResults(),
                    response.processorResults(),
                    response.errorMessage(),
                    response.createdAt()
            ));
        }
        return next;
    }

    ApiExecutionSuiteDataIteration toDataIteration(
            ApiDataFileDomainService.ApiDataFileRuntimeRow row,
            SuiteRunAggregate rowRun
    ) {
        long durationMs = rowRun.stepResults().stream()
                .map(ApiRunStepResultResponse::durationMs)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum();
        return new ApiExecutionSuiteDataIteration(
                1,
                row.rowIndex(),
                row.caseDesc(),
                row.values(),
                rowRun.success() ? "SUCCESS" : "FAILED",
                rowRun.stepResults().stream()
                        .filter(item -> !Boolean.TRUE.equals(item.success()))
                        .map(ApiRunStepResultResponse::stepName)
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse(null),
                rowRun.stepResults().size(),
                durationMs,
                rowRun.failureSummary()
        );
    }

    List<ApiExecutionSuiteDataIteration> readSuiteDataIterations(String json) {
        return ApiAutomationJsonSupport.readList(json, new com.fasterxml.jackson.core.type.TypeReference<>() {
        }, List.of());
    }
}
