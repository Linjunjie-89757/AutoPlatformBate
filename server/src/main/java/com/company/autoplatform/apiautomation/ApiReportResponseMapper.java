package com.company.autoplatform.apiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.execution.ReportEntity;
import com.company.autoplatform.execution.ReportMapper;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceService;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.company.autoplatform.apiautomation.ApiAutomationModels.*;
import static com.company.autoplatform.apiautomation.ApiExecutionRuntimeModels.*;

/**
 * Report response mapping helpers for {@link ApiReportDomainService}.
 */
@Component
public class ApiReportResponseMapper {

    private static final String OBJECT_TYPE_CASE = "API_CASE";
    private static final String OBJECT_TYPE_SCENARIO = "SCENARIO";
    private static final String OBJECT_TYPE_SUITE = "SUITE";
    private static final String CASE_KEY_PREFIX = "API_CASE:";
    private static final String SCENARIO_KEY_PREFIX = "SCENARIO:";
    private static final String SUITE_KEY_PREFIX = "SUITE:";

    private final ApiRunStepResultMapper runStepResultMapper;
    private final WorkspaceService workspaceService;
    private final ReportMapper reportMapper;

    public ApiReportResponseMapper(ApiRunStepResultMapper runStepResultMapper, WorkspaceService workspaceService, ReportMapper reportMapper) {
        this.runStepResultMapper = runStepResultMapper;
        this.workspaceService = workspaceService;
        this.reportMapper = reportMapper;
    }

ApiAutomationReportItem toCaseReportItem(ApiDefinitionCaseRunHistoryEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    return toCaseReportItem(entity, workspace, isArchived(entity.getReportId()));
}

ApiAutomationReportItem toCaseReportItem(
        ApiDefinitionCaseRunHistoryEntity entity,
        WorkspaceEntity workspace,
        boolean archived
) {
    return new ApiAutomationReportItem(
            CASE_KEY_PREFIX + entity.getId(),
            OBJECT_TYPE_CASE,
            entity.getId(),
            entity.getReportId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getCaseId(),
            entity.getCaseName(),
            entity.getCaseName(),
            entity.getRunResult(),
            entity.getFailureSummary(),
            1,
            isSuccessLike(entity.getRunResult()) ? 1 : 0,
            isSuccessLike(entity.getRunResult()) ? 0 : 1,
            0,
            entity.getStatusCode(),
            entity.getDurationMs(),
            entity.getResponseSize(),
            entity.getEnvironmentId(),
            entity.getEnvironmentName(),
            entity.getVariableSetId(),
            entity.getVariableSetName(),
            null,
            null,
            null,
            null,
            false,
            null,
            null,
            0,
            entity.getOperatorName(),
            entity.getCreatedAt(),
            archived
    );
}

ApiAutomationReportItem toSuiteReportItem(ApiExecutionSuiteRunHistoryEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    return toSuiteReportItem(entity, workspace, isArchived(entity.getReportId()));
}

ApiAutomationReportItem toSuiteReportItem(
        ApiExecutionSuiteRunHistoryEntity entity,
        WorkspaceEntity workspace,
        boolean archived
) {
    return new ApiAutomationReportItem(
            SUITE_KEY_PREFIX + entity.getId(),
            OBJECT_TYPE_SUITE,
            entity.getId(),
            entity.getReportId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getSuiteId(),
            entity.getSuiteName(),
            entity.getSuiteName(),
            entity.getResult(),
            entity.getFailureSummary(),
            entity.getTotalCount(),
            entity.getSuccessCount(),
            entity.getFailedCount(),
            entity.getSkippedCount(),
            null,
            entity.getDurationMs(),
            null,
            entity.getEnvironmentId(),
            null,
            entity.getVariableSetId(),
            null,
            entity.getRunMode(),
            entity.getRunOn(),
            entity.getBranchName(),
            entity.getTriggerSource(),
            entity.getDataDrivenEnabled(),
            entity.getDataFileId(),
            entity.getDataFileName(),
            entity.getDataRowCount(),
            entity.getOperatorName(),
            entity.getCreatedAt(),
            archived
    );
}

ApiAutomationReportItem toScenarioReportItem(ApiScenarioRunHistoryEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    return toScenarioReportItem(entity, workspace, isArchived(entity.getReportId()));
}

ApiAutomationReportItem toScenarioReportItem(
        ApiScenarioRunHistoryEntity entity,
        WorkspaceEntity workspace,
        boolean archived
) {
    return new ApiAutomationReportItem(
            SCENARIO_KEY_PREFIX + entity.getId(),
            OBJECT_TYPE_SCENARIO,
            entity.getId(),
            entity.getReportId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getScenarioId(),
            entity.getScenarioName(),
            entity.getScenarioName(),
            entity.getResult(),
            entity.getFailureSummary(),
            entity.getTotalCount(),
            entity.getSuccessCount(),
            entity.getFailedCount(),
            entity.getSkippedCount(),
            null,
            entity.getDurationMs(),
            null,
            entity.getEnvironmentId(),
            null,
            entity.getVariableSetId(),
            null,
            null,
            null,
            null,
            null,
            entity.getTestDatasetId() != null,
            entity.getTestDatasetId(),
            entity.getTestDatasetName(),
            entity.getDataIterationJson() == null ? 0 : readDataIterations(entity.getDataIterationJson()).size(),
            entity.getOperatorName(),
            entity.getCreatedAt(),
            archived
    );
}

ApiAutomationReportDetail toCaseReportDetail(ApiDefinitionCaseRunHistoryEntity entity) {
    ApiAutomationReportItem item = toCaseReportItem(entity);
    return new ApiAutomationReportDetail(
            item.reportKey(),
            item.objectType(),
            item.historyId(),
            item.reportId(),
            item.workspaceCode(),
            item.workspaceName(),
            item.objectId(),
            item.objectName(),
            item.reportName(),
            item.result(),
            item.failureSummary(),
            item.totalCount(),
            item.successCount(),
            item.failedCount(),
            item.skippedCount(),
            item.statusCode(),
            item.durationMs(),
            item.responseSize(),
            item.environmentId(),
            item.environmentName(),
            item.variableSetId(),
            item.variableSetName(),
            item.runMode(),
            item.runOn(),
            null,
            null,
            null,
            null,
            item.branchName(),
            item.triggerSource(),
            item.dataDrivenEnabled(),
            item.dataFileId(),
            item.dataFileName(),
            item.dataRowCount(),
            item.operatorName(),
            item.createdAt(),
            item.archived(),
            entity.getContextSnapshotJson(),
            List.of(),
            List.of(),
            listRunStepResponses(entity.getReportId())
    );
}

ApiAutomationReportDetail toSuiteReportDetail(ApiExecutionSuiteRunHistoryEntity entity) {
    ApiAutomationReportItem item = toSuiteReportItem(entity);
    return new ApiAutomationReportDetail(
            item.reportKey(),
            item.objectType(),
            item.historyId(),
            item.reportId(),
            item.workspaceCode(),
            item.workspaceName(),
            item.objectId(),
            item.objectName(),
            item.reportName(),
            item.result(),
            item.failureSummary(),
            item.totalCount(),
            item.successCount(),
            item.failedCount(),
            item.skippedCount(),
            item.statusCode(),
            item.durationMs(),
            item.responseSize(),
            item.environmentId(),
            item.environmentName(),
            item.variableSetId(),
            item.variableSetName(),
            item.runMode(),
            item.runOn(),
            entity.getContinueOnFailure(),
            entity.getGlobalTimeoutMs(),
            entity.getStepFailureRetryCount(),
            entity.getDefaultStepWaitMs(),
            item.branchName(),
            item.triggerSource(),
            item.dataDrivenEnabled(),
            item.dataFileId(),
            item.dataFileName(),
            item.dataRowCount(),
            item.operatorName(),
            item.createdAt(),
            item.archived(),
            entity.getContextSnapshotJson(),
            readSuiteDataIterations(entity.getDataIterationJson()),
            readSuiteItemSnapshots(entity.getItemSnapshotJson()),
            readSuiteStepResults(entity)
    );
}

ApiAutomationReportDetail toScenarioReportDetail(ApiScenarioRunHistoryEntity entity) {
    ApiAutomationReportItem item = toScenarioReportItem(entity);
    return new ApiAutomationReportDetail(
            item.reportKey(),
            item.objectType(),
            item.historyId(),
            item.reportId(),
            item.workspaceCode(),
            item.workspaceName(),
            item.objectId(),
            item.objectName(),
            item.reportName(),
            item.result(),
            item.failureSummary(),
            item.totalCount(),
            item.successCount(),
            item.failedCount(),
            item.skippedCount(),
            item.statusCode(),
            item.durationMs(),
            item.responseSize(),
            item.environmentId(),
            item.environmentName(),
            item.variableSetId(),
            item.variableSetName(),
            item.runMode(),
            item.runOn(),
            null,
            null,
            null,
            null,
            item.branchName(),
            item.triggerSource(),
            item.dataDrivenEnabled(),
            item.dataFileId(),
            item.dataFileName(),
            item.dataRowCount(),
            item.operatorName(),
            item.createdAt(),
            item.archived(),
            entity.getContextSnapshotJson(),
            readDataIterations(entity.getDataIterationJson()),
            List.of(),
            readStepResults(entity.getDetailJson(), entity.getReportId())
    );
}

List<ApiRunStepResultResponse> listRunStepResponses(Long reportId) {
    if (reportId == null) {
        return List.of();
    }
    return runStepResultMapper.selectList(new LambdaQueryWrapper<ApiRunStepResultEntity>()
                    .eq(ApiRunStepResultEntity::getReportId, reportId)
                    .orderByAsc(ApiRunStepResultEntity::getStepOrder))
            .stream()
            .map(this::toRunStepResponse)
            .toList();
}

ApiRunStepResultResponse toRunStepResponse(ApiRunStepResultEntity entity) {
    return new ApiRunStepResultResponse(
            entity.getId(),
            entity.getReportId(),
            entity.getStepOrder(),
            entity.getStepName(),
            entity.getDefinitionId(),
            Boolean.TRUE.equals(entity.getSuccess()),
            entity.getDurationMs(),
            ApiAutomationJsonSupport.read(entity.getRequestSnapshotJson(), ApiRequestSnapshot.class, null),
            ApiAutomationJsonSupport.read(entity.getResponseSnapshotJson(), ApiResponseSnapshot.class, null),
            ApiAutomationJsonSupport.readList(entity.getAssertionResultsJson(), new TypeReference<>() {
            }, List.of()),
            ApiAutomationJsonSupport.readList(entity.getExtractionResultsJson(), new TypeReference<>() {
            }, List.of()),
            ApiAutomationJsonSupport.readList(entity.getProcessorResultsJson(), new TypeReference<>() {
            }, List.of()),
            entity.getErrorMessage(),
            entity.getCreatedAt()
    );
}

List<ApiExecutionSuiteRunItemSnapshot> readSuiteItemSnapshots(String json) {
    return ApiAutomationJsonSupport.readList(json, new TypeReference<>() {
    }, List.of());
}

List<ApiExecutionSuiteDataIteration> readSuiteDataIterations(String json) {
    return readDataIterations(json);
}

List<ApiRunStepResultResponse> readSuiteStepResults(ApiExecutionSuiteRunHistoryEntity entity) {
    return readStepResults(entity.getDetailJson(), entity.getReportId());
}

List<ApiExecutionSuiteDataIteration> readDataIterations(String json) {
    return ApiAutomationJsonSupport.readList(json, new TypeReference<>() {
    }, List.of());
}

List<ApiRunStepResultResponse> readStepResults(String json, Long reportId) {
    List<ApiRunStepResultResponse> storedSteps = ApiAutomationJsonSupport.readList(json, new TypeReference<>() {
    }, List.of());
    if (!storedSteps.isEmpty()) {
        return storedSteps;
    }
    return listRunStepResponses(reportId);
}

    private boolean isArchived(Long reportId) {
        if (reportId == null) {
            return false;
        }
        ReportEntity report = reportMapper.selectById(reportId);
        return report != null && Boolean.TRUE.equals(report.getArchived());
    }

    private boolean isSuccessLike(String result) {
        String normalized = result == null ? "" : result.toUpperCase(Locale.ROOT);
        return normalized.contains("SUCCESS") || normalized.contains("PASS") || normalized.contains("DONE");
    }
}
