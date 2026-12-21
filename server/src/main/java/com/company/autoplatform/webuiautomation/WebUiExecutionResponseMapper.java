package com.company.autoplatform.webuiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceService;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.*;

/**
 * Response mapping and detail assembly helpers for {@link WebUiExecutionDomainService}.
 */
@Component
public class WebUiExecutionResponseMapper {

    private static final String EXECUTION_LOCATION_SERVER = "SERVER";

    private final WebUiRunMapper runMapper;
    private final WebUiRunStepMapper runStepMapper;
    private final WorkspaceService workspaceService;
    private final WebUiExecutionContextSupport executionContextSupport;

    public WebUiExecutionResponseMapper(
            WebUiRunMapper runMapper,
            WebUiRunStepMapper runStepMapper,
            WorkspaceService workspaceService,
            WebUiExecutionContextSupport executionContextSupport
    ) {
        this.runMapper = runMapper;
        this.runStepMapper = runStepMapper;
        this.workspaceService = workspaceService;
        this.executionContextSupport = executionContextSupport;
    }

List<WebUiRunStepResult> listRunStepResults(Long runId) {
    return runStepMapper.selectList(new LambdaQueryWrapper<WebUiRunStepEntity>()
                    .eq(WebUiRunStepEntity::getRunId, runId)
                    .orderByAsc(WebUiRunStepEntity::getSortOrder)
                    .orderByAsc(WebUiRunStepEntity::getId))
            .stream()
            .map(this::toRunStepResult)
            .toList();
}

WebUiRunSummary toRunSummary(WebUiRunEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    WebUiExecutionContextSupport.ExecutionContextSnapshot contextSnapshot =
            executionContextSupport.readExecutionContextSnapshot(entity.getContextSnapshotJson());
    String executionLocation = contextSnapshot == null || contextSnapshot.executionLocation() == null
            ? EXECUTION_LOCATION_SERVER
            : contextSnapshot.executionLocation();
    return new WebUiRunSummary(
            entity.getId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getBatchId(),
            entity.getBatchSortOrder(),
            entity.getCaseId(),
            entity.getCaseName(),
            entity.getEnvironmentId(),
            entity.getEnvironmentName(),
            entity.getStatus(),
            entity.getBrowserType(),
            entity.getHeadless(),
            entity.getBaseUrl(),
            entity.getDurationMs(),
            entity.getFailureSummary(),
            entity.getTotalSteps(),
            entity.getPassedSteps(),
            entity.getFailedSteps(),
            entity.getSkippedSteps(),
            entity.getOperatorName(),
            executionLocation,
            contextSnapshot == null ? null : contextSnapshot.localRunnerRunId(),
            entity.getStartedAt(),
            entity.getFinishedAt(),
            entity.getCreatedAt()
    );
}

WebUiRunBatchSummary toBatchSummary(WebUiRunBatchEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    return new WebUiRunBatchSummary(
            entity.getId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getBatchName(),
            entity.getSource(),
            entity.getEnvironmentId(),
            entity.getEnvironmentName(),
            entity.getStatus(),
            entity.getTotalCases(),
            entity.getSuccessCases(),
            entity.getFailedCases(),
            entity.getDurationMs(),
            entity.getFailureSummary(),
            entity.getOperatorName(),
            entity.getCiTokenId(),
            entity.getExternalBuildId(),
            entity.getStartedAt(),
            entity.getFinishedAt(),
            entity.getCreatedAt()
    );
}

WebUiRunStepResult toRunStepResult(WebUiRunStepEntity entity) {
    String screenshotUrl = entity.getScreenshotArtifactId() == null
            ? null
            : "/api/automation/web/runs/" + entity.getRunId()
            + "/artifacts/" + entity.getScreenshotArtifactId() + "/download";
    return new WebUiRunStepResult(
            entity.getId(),
            entity.getCaseStepId(),
            entity.getStepName(),
            entity.getStepType(),
            entity.getStatus(),
            entity.getLocatorType(),
            entity.getLocatorValue(),
            entity.getInputValueSnapshot(),
            entity.getDurationMs(),
            entity.getErrorMessage(),
            entity.getScreenshotArtifactId(),
            screenshotUrl,
            entity.getSortOrder(),
            entity.getStartedAt(),
            entity.getFinishedAt()
    );
}

WebUiRunStepResult withPublicArtifactUrl(WebUiRunStepResult step, Long runId, String token) {
    if (step.screenshotArtifactId() == null) {
        return step;
    }
    return new WebUiRunStepResult(
            step.id(),
            step.caseStepId(),
            step.stepName(),
            step.stepType(),
            step.status(),
            step.locatorType(),
            step.locatorValue(),
            step.inputValueSnapshot(),
            step.durationMs(),
            step.errorMessage(),
            step.screenshotArtifactId(),
            "/api/public/automation/web/report-shares/" + token
                    + "/runs/" + runId
                    + "/artifacts/" + step.screenshotArtifactId() + "/download",
            step.sortOrder(),
            step.startedAt(),
            step.finishedAt()
    );
}

WebUiRunBatchDetail buildBatchDetail(WebUiRunBatchEntity batch) {
    List<WebUiRunSummary> runs = runMapper.selectList(new LambdaQueryWrapper<WebUiRunEntity>()
                    .eq(WebUiRunEntity::getBatchId, batch.getId())
                    .orderByAsc(WebUiRunEntity::getBatchSortOrder)
                    .orderByAsc(WebUiRunEntity::getId))
            .stream()
            .map(this::toRunSummary)
            .toList();
    return new WebUiRunBatchDetail(toBatchSummary(batch), runs);
}

WebUiRunDetail buildRunDetail(WebUiRunEntity entity, boolean publicArtifactUrls, String token) {
    List<WebUiRunStepResult> steps = listRunStepResults(entity.getId());
    return new WebUiRunDetail(
            toRunSummary(entity),
            executionContextSupport.readExecutionContextSnapshot(entity.getContextSnapshotJson()),
            publicArtifactUrls ? steps.stream()
                    .map(step -> withPublicArtifactUrl(step, entity.getId(), token))
                    .toList() : steps
    );
}
}
