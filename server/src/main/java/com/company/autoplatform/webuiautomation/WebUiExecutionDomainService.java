package com.company.autoplatform.webuiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.autoplatform.apiautomation.ApiWorkspaceScopeSupport;
import com.company.autoplatform.auth.CurrentUserContext;
import com.company.autoplatform.auth.CurrentUserPrincipal;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.NotFoundException;
import com.company.autoplatform.common.PageResponse;
import com.company.autoplatform.runner.LocalRunnerModels.CreateRunnerTaskCommand;
import com.company.autoplatform.runner.LocalRunnerService;
import com.company.autoplatform.runner.LocalRunnerTaskFinalResultEvent;
import com.company.autoplatform.settings.MockApplicationEntity;
import com.company.autoplatform.settings.MockApplicationMapper;
import com.company.autoplatform.settings.MockReleaseEntity;
import com.company.autoplatform.settings.MockReleaseMapper;
import com.company.autoplatform.settings.MockExecutionCredentialService;
import com.company.autoplatform.settings.ParamSetEntity;
import com.company.autoplatform.settings.ParamSetMapper;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceService;
import com.company.autoplatform.webuiautomation.WebUiEnvironmentResolver.EnvironmentResolution;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.defaultList;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeBrowserType;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeCaseTimeout;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeScreenshotPolicy;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeStatus;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeStepTimeout;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeStepType;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.validateStepRequirements;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.*;

@Service
public class WebUiExecutionDomainService {

    private static final String RUNNING = "RUNNING";
    private static final String SUCCESS = "SUCCESS";
    private static final String FAILED = "FAILED";
    private static final String PASSED = "PASSED";
    private static final String SKIPPED = "SKIPPED";
    private static final String MANUAL = "MANUAL";
    private static final String CI = "CI";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String EXECUTION_LOCATION_SERVER = "SERVER";
    private static final String EXECUTION_LOCATION_LOCAL_RUNNER = "LOCAL_RUNNER";

    private final WebUiRunBatchMapper runBatchMapper;
    private final WebUiCiTokenMapper ciTokenMapper;
    private final WebUiRunMapper runMapper;
    private final WebUiRunStepMapper runStepMapper;
    private final WebUiRunArtifactMapper runArtifactMapper;
    private final WebUiCaseMapper caseMapper;
    private final WebUiCaseStepMapper caseStepMapper;
    private final WebUiEnvironmentResolver environmentResolver;
    private final WorkspaceService workspaceService;
    private final ApiWorkspaceScopeSupport workspaceScopeSupport;
    private final ObjectProvider<WebUiBrowserRunner> browserRunnerProvider;
    private final LocalRunnerService localRunnerService;
    private final WebUiArtifactStorageService artifactStorageService;
    private final WebUiExecutionContextSupport executionContextSupport;
    private final WebUiLocatorContextSupport locatorContextSupport;
    private final WebUiUploadArtifactBindingSupport uploadArtifactBindingSupport;
    private final WebUiExecutionNotificationPublisher notificationPublisher;
    private final WebUiExecutionProfileResolver profileResolver;
    private final WebUiExecutionResponseMapper responseMapper;
    private final WebUiLocalRunnerPayloadSupport payloadSupport;
    private final WebUiCiBatchSupport ciBatchSupport;

    public WebUiExecutionDomainService(
            WebUiRunBatchMapper runBatchMapper,
            WebUiCiTokenMapper ciTokenMapper,
            WebUiRunMapper runMapper,
            WebUiRunStepMapper runStepMapper,
            WebUiRunArtifactMapper runArtifactMapper,
            WebUiCaseMapper caseMapper,
            WebUiCaseStepMapper caseStepMapper,
            WebUiEnvironmentResolver environmentResolver,
            WorkspaceService workspaceService,
            ApiWorkspaceScopeSupport workspaceScopeSupport,
            ObjectProvider<WebUiBrowserRunner> browserRunnerProvider,
            LocalRunnerService localRunnerService,
            WebUiArtifactStorageService artifactStorageService,
            WebUiExecutionContextSupport executionContextSupport,
            WebUiLocatorContextSupport locatorContextSupport,
            WebUiUploadArtifactBindingSupport uploadArtifactBindingSupport,
            WebUiExecutionNotificationPublisher notificationPublisher,
            WebUiExecutionProfileResolver profileResolver,
            WebUiExecutionResponseMapper responseMapper,
            WebUiLocalRunnerPayloadSupport payloadSupport,
            WebUiCiBatchSupport ciBatchSupport,
            @Value("${autoplatform.mock.public-base-url:http://localhost:${server.port:8080}/api/mock}") String mockPublicBaseUrl
    ) {
        this.runBatchMapper = runBatchMapper;
        this.ciTokenMapper = ciTokenMapper;
        this.runMapper = runMapper;
        this.runStepMapper = runStepMapper;
        this.runArtifactMapper = runArtifactMapper;
        this.caseMapper = caseMapper;
        this.caseStepMapper = caseStepMapper;
        this.environmentResolver = environmentResolver;
        this.workspaceService = workspaceService;
        this.workspaceScopeSupport = workspaceScopeSupport;
        this.browserRunnerProvider = browserRunnerProvider;
        this.localRunnerService = localRunnerService;
        this.artifactStorageService = artifactStorageService;
        this.executionContextSupport = executionContextSupport;
        this.locatorContextSupport = locatorContextSupport;
        this.uploadArtifactBindingSupport = uploadArtifactBindingSupport;
        this.notificationPublisher = notificationPublisher;
        this.profileResolver = profileResolver;
        this.responseMapper = responseMapper;
        this.payloadSupport = payloadSupport;
        this.ciBatchSupport = ciBatchSupport;
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiRunResponse runCase(Long id, String workspaceCode, WebUiRunRequest request) {
        WebUiCaseEntity webCase = requireCase(id);
        workspaceScopeSupport.validateReadable(webCase.getWorkspaceId(), workspaceCode, "Current workspace cannot run the web UI case");
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(webCase.getWorkspaceId()).getWorkspaceCode());
        List<WebUiCaseStepEntity> enabledSteps = listEnabledSteps(webCase.getId());
        if (enabledSteps.isEmpty()) {
            throw new BadRequestException("Web UI case has no enabled steps");
        }
        EnvironmentResolution environment = environmentResolver.resolve(request == null ? null : request.environmentId(), webCase.getWorkspaceId());
        RunProfile profile = profileResolver.resolveRunProfile(
                webCase,
                environment,
                request == null ? null : request.headless(),
                request == null ? null : request.variableSetId(),
                request == null ? null : request.mockApplicationId(),
                request == null ? null : request.mockReleaseId(),
                request == null ? null : request.mockEnabled(),
                request == null ? null : request.runtimeVariables()
        );
        return execute(webCase, enabledSteps, profile, true, null, null, CurrentUserContext.require().displayName());
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiLocalRunnerRunResponse createLocalRunnerRun(Long id, String workspaceCode, WebUiRunRequest request) {
        WebUiCaseEntity webCase = requireCase(id);
        workspaceScopeSupport.validateReadable(webCase.getWorkspaceId(), workspaceCode, "Current workspace cannot run the web UI case");
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.requireWorkspaceById(webCase.getWorkspaceId()).getWorkspaceCode());
        List<WebUiCaseStepEntity> enabledSteps = listEnabledSteps(webCase.getId());
        if (enabledSteps.isEmpty()) {
            throw new BadRequestException("Web UI case has no enabled steps");
        }
        EnvironmentResolution environment = environmentResolver.resolve(request == null ? null : request.environmentId(), webCase.getWorkspaceId());
        RunProfile profile = profileResolver.resolveRunProfile(
                webCase,
                environment,
                request == null ? null : request.headless(),
                request == null ? null : request.variableSetId(),
                request == null ? null : request.mockApplicationId(),
                request == null ? null : request.mockReleaseId(),
                request == null ? null : request.mockEnabled(),
                request == null ? null : request.runtimeVariables()
        );
        List<WebUiCaseStepEntity> runtimeSteps = resolveRuntimeSteps(enabledSteps, profile.variables());
        WebUiRunEntity run = createRun(webCase, profile, runtimeSteps.size(), null, null, CurrentUserContext.require().displayName());
        run.setContextSnapshotJson(profile.contextSnapshotJson());
        runMapper.updateById(run);
        List<Map<String, Object>> artifactRefs = payloadSupport.buildLocalRunnerArtifactRefs(
                runtimeSteps,
                request == null ? null : request.artifactRefs()
        );

        CreateRunnerTaskCommand command = new CreateRunnerTaskCommand(
                workspace.getId(),
                workspace.getWorkspaceCode(),
                null,
                "WEB_CASE_RUN",
                "LOCAL_RUNNER",
                request == null ? null : request.runnerId(),
                String.valueOf(CurrentUserContext.require().userId()),
                "1.0",
                MANUAL,
                5,
                null,
                payloadSupport.buildLocalRunnerEnvironmentSnapshot(profile),
                payloadSupport.buildLocalRunnerVariableSnapshot(profile),
                Map.of(),
                Map.of(),
                artifactRefs,
                List.of(),
                Map.of(
                        "screenshotPolicy", "ON_FAILURE",
                        "screenshotUploadMode", "FAILURE_ONLY",
                        "format", "WEBP",
                        "quality", 75
                ),
                Map.of(
                        "caseSnapshot", payloadSupport.buildLocalRunnerCaseSnapshot(run, webCase, profile, runtimeSteps),
                        "runOptions", Map.of(
                                "debugMode", false,
                                "formalReport", true
                        )
                )
        );
        var runnerTask = localRunnerService.createDebugTask(command);
        WebUiExecutionContextSupport.ExecutionContextSnapshot snapshot =
                executionContextSupport.readExecutionContextSnapshot(profile.contextSnapshotJson());
        if (snapshot != null) {
            run.setContextSnapshotJson(executionContextSupport.toJson(new WebUiExecutionContextSupport.ExecutionContextSnapshot(
                    snapshot.environment(),
                    snapshot.variableSetId(),
                    snapshot.variableSetName(),
                    snapshot.variableSets(),
                    snapshot.mock(),
                    snapshot.variables(),
                    EXECUTION_LOCATION_LOCAL_RUNNER,
                    runnerTask.runId()
            ), "Failed to serialize Web UI local runner execution context snapshot"));
            run.setUpdatedAt(LocalDateTime.now());
            runMapper.updateById(run);
        }
        return new WebUiLocalRunnerRunResponse(
                new WebUiRunResponse(
                        run.getId(),
                        run.getBatchId(),
                        run.getCaseId(),
                        run.getCaseName(),
                        RUNNING,
                        null,
                        null,
                        runtimeSteps.size(),
                        0,
                        0,
                        0,
                        List.of()
                ),
                runnerTask
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiBatchRunResponse runBatch(String workspaceCode, WebUiBatchRunRequest request) {
        List<Long> caseIds = ciBatchSupport.normalizeBatchCaseIds(request == null ? null : request.caseIds());

        WebUiCaseEntity firstCase = requireCase(caseIds.getFirst());
        workspaceScopeSupport.validateReadable(firstCase.getWorkspaceId(), workspaceCode, "Current workspace cannot run the web UI case");
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.requireWorkspaceById(firstCase.getWorkspaceId()).getWorkspaceCode());
        return executeBatch(
                workspace,
                caseIds,
                request == null ? null : request.batchName(),
                request == null ? null : request.environmentId(),
                request == null ? null : request.headless(),
                request != null && Boolean.TRUE.equals(request.stopOnFailure()),
                request == null ? null : request.variableSetId(),
                request == null ? null : request.mockApplicationId(),
                request == null ? null : request.mockReleaseId(),
                request == null ? null : request.mockEnabled(),
                request == null ? null : request.runtimeVariables(),
                MANUAL,
                null,
                null,
                CurrentUserContext.require().displayName()
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiCiBatchRunResponse runCiBatch(String authorization, WebUiCiBatchRunRequest request) {
        WebUiCiTokenEntity token = ciBatchSupport.requireCiToken(authorization);
        if (request == null) {
            throw new BadRequestException("Web UI CI batch run request cannot be empty");
        }
        WorkspaceEntity workspace = workspaceService.requireWorkspace(request.workspaceCode());
        if (!workspace.getId().equals(token.getWorkspaceId())) {
            throw new BadRequestException("Web UI CI token does not belong to the requested workspace");
        }
        WebUiBatchRunResponse response = executeBatch(
                workspace,
                ciBatchSupport.normalizeBatchCaseIds(request.caseIds()),
                request.batchName(),
                request.environmentId(),
                request.headless(),
                Boolean.TRUE.equals(request.stopOnFailure()),
                request.variableSetId(),
                null,
                null,
                null,
                request.runtimeVariables(),
                CI,
                token.getId(),
                request.externalBuildId(),
                "CI:" + token.getTokenName()
        );
        LocalDateTime now = LocalDateTime.now();
        token.setLastUsedAt(now);
        token.setUpdatedAt(now);
        ciTokenMapper.updateById(token);

        String reportUrl = "/automation/web?tab=batches&batchId=" + response.batchId();
        return new WebUiCiBatchRunResponse(
                response.batchId(),
                response.batchName(),
                response.status(),
                SUCCESS.equals(response.status()),
                response.totalCases(),
                response.successCases(),
                response.failedCases(),
                response.durationMs(),
                response.failureSummary(),
                blankToNull(request.externalBuildId()),
                reportUrl,
                ciBatchSupport.buildCiSummaryText(response),
                ciBatchSupport.buildCiFailedRuns(response.runs()),
                response.runs()
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiRunResponse debugRunCase(String headerWorkspaceCode, DebugRunWebUiCaseRequest request) {
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.resolveTargetWorkspace(headerWorkspaceCode, request.workspaceCode()));
        List<WebUiCaseStepEntity> enabledSteps = buildDebugSteps(request.steps()).stream()
                .filter(step -> step.getEnabled() == null || step.getEnabled())
                .toList();
        if (enabledSteps.isEmpty()) {
            throw new BadRequestException("Web UI debug run has no enabled steps");
        }
        EnvironmentResolution environment = environmentResolver.resolve(request.environmentId(), workspace.getId());
        WebUiCaseEntity debugCase = new WebUiCaseEntity();
        debugCase.setId(request.caseId());
        debugCase.setWorkspaceId(workspace.getId());
        debugCase.setCaseName(request.caseName().trim());
        debugCase.setBaseUrl(blankToNull(request.baseUrl()));
        debugCase.setBrowserType(normalizeBrowserType(request.browserType()));
        debugCase.setHeadless(request.headless() == null || request.headless());
        debugCase.setDefaultTimeoutMs(normalizeCaseTimeout(request.defaultTimeoutMs()));
        debugCase.setStatus(normalizeStatus(request.status()));
        RunProfile profile = profileResolver.resolveRunProfile(debugCase, environment, request.headless(), request.variableSetId(), request.mockApplicationId(), request.mockReleaseId(), request.mockEnabled(), request.runtimeVariables());
        return execute(debugCase, enabledSteps, profile, false, null, null, CurrentUserContext.require().displayName());
    }

    public PageResponse<WebUiRunBatchSummary> listBatches(
            String workspaceCode,
            String keyword,
            String status,
            Integer pageNo,
            Integer pageSize
    ) {
        LambdaQueryWrapper<WebUiRunBatchEntity> query = new LambdaQueryWrapper<>();
        workspaceScopeSupport.applyWorkspaceScope(query, WebUiRunBatchEntity::getWorkspaceId, workspaceCode);
        String trimmedKeyword = blankToNull(keyword);
        if (trimmedKeyword != null) {
            query.like(WebUiRunBatchEntity::getBatchName, trimmedKeyword);
        }
        String trimmedStatus = blankToNull(status);
        if (trimmedStatus != null) {
            query.eq(WebUiRunBatchEntity::getStatus, trimmedStatus.toUpperCase(Locale.ROOT));
        }
        int safePageNo = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize == null || pageSize < 1 ? 10 : pageSize;
        Page<WebUiRunBatchEntity> page = runBatchMapper.selectPage(
                new Page<>(safePageNo, safePageSize),
                query.orderByDesc(WebUiRunBatchEntity::getCreatedAt)
                        .orderByDesc(WebUiRunBatchEntity::getId));
        List<WebUiRunBatchSummary> items = page.getRecords().stream()
                .map(responseMapper::toBatchSummary)
                .toList();
        return PageResponse.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public WebUiRunBatchDetail getBatch(Long id, String workspaceCode) {
        WebUiRunBatchEntity batch = requireBatch(id);
        workspaceScopeSupport.validateReadable(batch.getWorkspaceId(), workspaceCode, "Current workspace cannot access the web UI batch");
        return responseMapper.buildBatchDetail(batch);
    }

    WebUiRunBatchDetail getSharedBatch(Long id, Long workspaceId) {
        WebUiRunBatchEntity batch = requireBatch(id);
        if (!workspaceId.equals(batch.getWorkspaceId())) {
            throw new NotFoundException("Web UI run batch not found");
        }
        return responseMapper.buildBatchDetail(batch);
    }

    public PageResponse<WebUiRunSummary> listRuns(
            String workspaceCode,
            Long caseId,
            String keyword,
            String status,
            Integer pageNo,
            Integer pageSize
    ) {
        LambdaQueryWrapper<WebUiRunEntity> query = new LambdaQueryWrapper<>();
        workspaceScopeSupport.applyWorkspaceScope(query, WebUiRunEntity::getWorkspaceId, workspaceCode);
        if (caseId != null) {
            query.eq(WebUiRunEntity::getCaseId, caseId);
        }
        String trimmedKeyword = blankToNull(keyword);
        if (trimmedKeyword != null) {
            query.like(WebUiRunEntity::getCaseName, trimmedKeyword);
        }
        String trimmedStatus = blankToNull(status);
        if (trimmedStatus != null) {
            query.eq(WebUiRunEntity::getStatus, trimmedStatus.toUpperCase(Locale.ROOT));
        }
        int safePageNo = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize == null || pageSize < 1 ? 10 : pageSize;
        Page<WebUiRunEntity> page = runMapper.selectPage(
                new Page<>(safePageNo, safePageSize),
                query.orderByDesc(WebUiRunEntity::getCreatedAt)
                        .orderByDesc(WebUiRunEntity::getId));
        List<WebUiRunSummary> items = page.getRecords().stream()
                .map(responseMapper::toRunSummary)
                .toList();
        return PageResponse.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public WebUiRunDetail getRun(Long id, String workspaceCode) {
        WebUiRunEntity entity = requireRun(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot access the web UI run");
        return responseMapper.buildRunDetail(entity, false, null);
    }

    WebUiRunDetail getSharedRun(Long id, Long workspaceId, String token) {
        WebUiRunEntity entity = requireRun(id);
        if (!workspaceId.equals(entity.getWorkspaceId())) {
            throw new NotFoundException("Web UI run not found");
        }
        return responseMapper.buildRunDetail(entity, true, token);
    }

    private WebUiRunResponse execute(
            WebUiCaseEntity webCase,
            List<WebUiCaseStepEntity> enabledSteps,
            RunProfile profile,
            boolean updateCaseLastRun,
            Long batchId,
            Integer batchSortOrder,
            String operatorName
    ) {
        WebUiBrowserRunner browserRunner = browserRunnerProvider.getIfAvailable();
        if (browserRunner == null) {
            throw new BadRequestException("Web UI browser runner is not configured");
        }
        List<WebUiCaseStepEntity> runtimeSteps = resolveRuntimeSteps(enabledSteps, profile.variables());
        WebUiRunEntity run = createRun(webCase, profile, runtimeSteps.size(), batchId, batchSortOrder, operatorName);
        List<WebUiRunStepResult> stepResults = new ArrayList<>();
        boolean stopRemaining = false;
        LocalDateTime startedAt = run.getStartedAt();

        List<WebUiBrowserRunner.StepExecutionResult> executionResults = browserRunner.run(new WebUiBrowserRunner.WebUiRunContext(
                profile.browserType(),
                profile.headless(),
                profile.baseUrl(),
                profile.defaultTimeoutMs(),
                profile.mockExecutionToken() == null ? Map.of() : Map.of(MockExecutionCredentialService.HEADER, profile.mockExecutionToken()),
                runtimeSteps
        ));

        for (WebUiCaseStepEntity step : runtimeSteps) {
            if (stopRemaining) {
                stepResults.add(persistSkippedStep(run.getId(), step));
                continue;
            }
            WebUiBrowserRunner.StepExecutionResult result = findResult(step, executionResults);
            if (result == null) {
                result = new WebUiBrowserRunner.StepExecutionResult(step, false, 0L, "Step was not executed by browser runner", null);
            }
            WebUiRunStepResult persisted = persistExecutedStep(run, result);
            stepResults.add(persisted);
            if (!result.success() && !Boolean.TRUE.equals(step.getContinueOnFailure())) {
                stopRemaining = true;
            }
        }

        int passedSteps = (int) stepResults.stream().filter(step -> PASSED.equals(step.status())).count();
        int failedSteps = (int) stepResults.stream().filter(step -> FAILED.equals(step.status())).count();
        int skippedSteps = (int) stepResults.stream().filter(step -> SKIPPED.equals(step.status())).count();
        String status = failedSteps > 0 ? FAILED : SUCCESS;
        String failureSummary = stepResults.stream()
                .filter(step -> FAILED.equals(step.status()))
                .map(WebUiRunStepResult::errorMessage)
                .filter(message -> message != null && !message.isBlank())
                .findFirst()
                .orElse(null);
        LocalDateTime finishedAt = LocalDateTime.now();
        long durationMs = Math.max(0L, Duration.between(startedAt, finishedAt).toMillis());
        run.setStatus(status);
        run.setPassedSteps(passedSteps);
        run.setFailedSteps(failedSteps);
        run.setSkippedSteps(skippedSteps);
        run.setDurationMs(durationMs);
        run.setFailureSummary(failureSummary);
        run.setContextSnapshotJson(profile.contextSnapshotJson());
        run.setFinishedAt(finishedAt);
        run.setUpdatedAt(finishedAt);
        runMapper.updateById(run);

        if (updateCaseLastRun) {
            webCase.setLastRunResult(status);
            webCase.setLastRunAt(finishedAt);
            webCase.setUpdatedAt(finishedAt);
            caseMapper.updateById(webCase);
        }

        if (batchId == null) {
            notificationPublisher.publishRun(run);
        }

        return new WebUiRunResponse(
                run.getId(),
                run.getBatchId(),
                run.getCaseId(),
                run.getCaseName(),
                status,
                durationMs,
                failureSummary,
                runtimeSteps.size(),
                passedSteps,
                failedSteps,
                skippedSteps,
                stepResults
        );
    }

    private WebUiRunEntity createRun(
            WebUiCaseEntity webCase,
            RunProfile profile,
            int totalSteps,
            Long batchId,
            Integer batchSortOrder,
            String operatorName
    ) {
        LocalDateTime now = LocalDateTime.now();
        WebUiRunEntity run = new WebUiRunEntity();
        run.setWorkspaceId(webCase.getWorkspaceId());
        run.setCaseId(webCase.getId());
        run.setCaseName(webCase.getCaseName());
        run.setBatchId(batchId);
        run.setBatchSortOrder(batchSortOrder);
        run.setEnvironmentId(profile.environmentId());
        run.setEnvironmentName(profile.environmentName());
        run.setStatus(RUNNING);
        run.setBrowserType(profile.browserType());
        run.setHeadless(profile.headless());
        run.setBaseUrl(profile.baseUrl());
        run.setTotalSteps(totalSteps);
        run.setPassedSteps(0);
        run.setFailedSteps(0);
        run.setSkippedSteps(0);
        run.setOperatorName(operatorName);
        CurrentUserPrincipal currentUser = currentUserOrNull();
        run.setOperatorId(currentUser == null ? null : currentUser.userId());
        run.setStartedAt(now);
        run.setCreatedAt(now);
        run.setUpdatedAt(now);
        runMapper.insert(run);
        return run;
    }

    private WebUiRunBatchEntity createBatch(
            WorkspaceEntity workspace,
            String batchName,
            String source,
            EnvironmentResolution environment,
            Long ciTokenId,
            String externalBuildId,
            int totalCases,
            String operatorName
    ) {
        LocalDateTime now = LocalDateTime.now();
        WebUiRunBatchEntity batch = new WebUiRunBatchEntity();
        batch.setWorkspaceId(workspace.getId());
        batch.setBatchName(batchName);
        batch.setSource(source);
        batch.setEnvironmentId(environment == null ? null : environment.bridgeId());
        batch.setEnvironmentName(environment == null ? null : environment.name());
        batch.setStatus(RUNNING);
        batch.setTotalCases(totalCases);
        batch.setSuccessCases(0);
        batch.setFailedCases(0);
        batch.setDurationMs(0L);
        batch.setOperatorName(operatorName);
        batch.setCiTokenId(ciTokenId);
        batch.setExternalBuildId(blankToNull(externalBuildId));
        batch.setStartedAt(now);
        batch.setCreatedAt(now);
        batch.setUpdatedAt(now);
        runBatchMapper.insert(batch);
        return batch;
    }

    private WebUiBatchRunResponse executeBatch(
            WorkspaceEntity workspace,
            List<Long> caseIds,
            String batchName,
            Long environmentId,
            Boolean headless,
            boolean stopOnFailure,
            Long variableSetId,
            Long mockApplicationId,
            Long mockReleaseId,
            Boolean mockEnabled,
            Map<String, String> runtimeVariables,
            String source,
            Long ciTokenId,
            String externalBuildId,
            String operatorName
    ) {
        EnvironmentResolution environment = environmentResolver.resolve(environmentId, workspace.getId());
        WebUiRunBatchEntity batch = createBatch(
                workspace,
                blankToNull(batchName) == null ? "Web UI batch run" : batchName.trim(),
                source,
                environment,
                ciTokenId,
                externalBuildId,
                caseIds.size(),
                operatorName
        );

        List<WebUiRunSummary> runSummaries = new ArrayList<>();
        int sortOrder = 1;
        for (Long caseId : caseIds) {
            WebUiCaseEntity webCase = requireCase(caseId);
            if (!workspace.getId().equals(webCase.getWorkspaceId())) {
                throw new BadRequestException("All web UI cases in a batch must belong to the same workspace");
            }
            List<WebUiCaseStepEntity> enabledSteps = listEnabledSteps(webCase.getId());
            if (enabledSteps.isEmpty()) {
                throw new BadRequestException("Web UI case has no enabled steps: " + webCase.getCaseName());
            }
            RunProfile profile = profileResolver.resolveRunProfile(webCase, environment, headless, variableSetId, mockApplicationId, mockReleaseId, mockEnabled, runtimeVariables);
            WebUiRunResponse runResponse = execute(webCase, enabledSteps, profile, true, batch.getId(), sortOrder, operatorName);
            runSummaries.add(responseMapper.toRunSummary(requireRun(runResponse.runId())));
            sortOrder++;
            if (stopOnFailure && FAILED.equals(runResponse.status())) {
                break;
            }
        }

        WebUiRunBatchEntity finishedBatch = ciBatchSupport.finishBatch(batch, runSummaries);
        return new WebUiBatchRunResponse(
                finishedBatch.getId(),
                finishedBatch.getBatchName(),
                finishedBatch.getStatus(),
                finishedBatch.getTotalCases(),
                finishedBatch.getSuccessCases(),
                finishedBatch.getFailedCases(),
                finishedBatch.getDurationMs(),
                finishedBatch.getFailureSummary(),
                runSummaries
        );
    }

    public WebUiArtifactFileDownload downloadArtifact(Long runId, Long artifactId, String workspaceCode) {
        WebUiRunEntity run = requireRun(runId);
        workspaceScopeSupport.validateReadable(run.getWorkspaceId(), workspaceCode, "Current workspace cannot access the web UI artifact");
        return loadArtifact(run, artifactId);
    }

    @EventListener
    @Transactional(rollbackFor = Exception.class)
    public void handleLocalRunnerTaskFinalResult(LocalRunnerTaskFinalResultEvent event) {
        if (!"WEB_CASE_RUN".equals(event.taskType())) {
            return;
        }
        Map<String, Object> caseSnapshot = mapValue(event.payload().get("caseSnapshot"));
        Long formalRunId = longValue(caseSnapshot.get("formalRunId"));
        if (formalRunId == null) {
            return;
        }
        WebUiRunEntity run = requireRun(formalRunId);
        if (run.getFinishedAt() != null) {
            return;
        }

        Map<String, Object> reportData = mapValue(event.result().get("reportData"));
        List<Map<String, Object>> stepResults = listMapValue(reportData.get("stepResults"));
        List<Map<String, Object>> stepSnapshots = listMapValue(caseSnapshot.get("steps"));
        if (stepResults.isEmpty() && "FAILED".equals(event.status())) {
            stepResults = buildFailedLocalRunnerStepResults(stepSnapshots, stringValue(event.result().get("errorMessage")));
        }
        LocalDateTime finishedAt = LocalDateTime.now();
        List<WebUiRunStepResult> persistedSteps = new ArrayList<>();
        for (Map<String, Object> stepResult : stepResults) {
            Map<String, Object> stepSnapshot = findLocalRunnerStepSnapshot(stepSnapshots, stepResult);
            persistedSteps.add(persistLocalRunnerStep(run, stepSnapshot, stepResult, finishedAt));
        }

        int passedSteps = (int) persistedSteps.stream().filter(step -> PASSED.equals(step.status())).count();
        int failedSteps = (int) persistedSteps.stream().filter(step -> FAILED.equals(step.status())).count();
        int skippedSteps = (int) persistedSteps.stream().filter(step -> SKIPPED.equals(step.status())).count();
        String status = failedSteps > 0 || "FAILED".equals(event.status()) ? FAILED : SUCCESS;
        String failureSummary = persistedSteps.stream()
                .filter(step -> FAILED.equals(step.status()))
                .map(WebUiRunStepResult::errorMessage)
                .filter(message -> message != null && !message.isBlank())
                .findFirst()
                .orElse("FAILED".equals(event.status()) ? stringValue(event.result().get("errorMessage")) : null);
        long durationMs = longValue(event.result().get("durationMs")) == null
                ? Math.max(0L, Duration.between(run.getStartedAt(), finishedAt).toMillis())
                : longValue(event.result().get("durationMs"));

        run.setStatus(status);
        run.setPassedSteps(passedSteps);
        run.setFailedSteps(failedSteps);
        run.setSkippedSteps(skippedSteps);
        run.setDurationMs(durationMs);
        run.setFailureSummary(failureSummary);
        run.setFinishedAt(finishedAt);
        run.setUpdatedAt(finishedAt);
        runMapper.updateById(run);

        if (run.getCaseId() != null) {
            WebUiCaseEntity webCase = caseMapper.selectById(run.getCaseId());
            if (webCase != null) {
                webCase.setLastRunResult(status);
                webCase.setLastRunAt(finishedAt);
                webCase.setUpdatedAt(finishedAt);
                caseMapper.updateById(webCase);
            }
        }
        if (run.getBatchId() == null) {
            notificationPublisher.publishRun(run);
        }
    }

    private CurrentUserPrincipal currentUserOrNull() {
        try {
            return CurrentUserContext.require();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    WebUiArtifactFileDownload downloadSharedArtifact(Long runId, Long artifactId, Long workspaceId) {
        WebUiRunEntity run = requireRun(runId);
        if (!workspaceId.equals(run.getWorkspaceId())) {
            throw new NotFoundException("Web UI artifact not found");
        }
        return loadArtifact(run, artifactId);
    }

    private WebUiArtifactFileDownload loadArtifact(WebUiRunEntity run, Long artifactId) {
        WebUiRunArtifactEntity artifact = runArtifactMapper.selectById(artifactId);
        if (artifact == null || !run.getId().equals(artifact.getRunId()) || !run.getWorkspaceId().equals(artifact.getWorkspaceId())) {
            throw new NotFoundException("Web UI artifact not found");
        }
        return artifactStorageService.load(artifact);
    }

    private WebUiRunStepResult persistExecutedStep(WebUiRunEntity run, WebUiBrowserRunner.StepExecutionResult result) {
        WebUiCaseStepEntity step = result.step();
        LocalDateTime now = LocalDateTime.now();
        WebUiRunArtifactEntity artifact = persistScreenshotArtifact(run, step, result.screenshotBytes(), now);
        WebUiRunStepEntity entity = new WebUiRunStepEntity();
        entity.setRunId(run.getId());
        entity.setCaseStepId(step.getId());
        entity.setStepName(step.getStepName());
        entity.setStepType(step.getStepType());
        entity.setStatus(result.success() ? PASSED : FAILED);
        entity.setLocatorType(step.getLocatorType());
        entity.setLocatorValue(step.getLocatorValue());
        entity.setInputValueSnapshot(step.getInputValue());
        entity.setDurationMs(result.durationMs());
        entity.setErrorMessage(result.errorMessage());
        entity.setScreenshotArtifactId(artifact == null ? null : artifact.getId());
        entity.setSortOrder(step.getSortOrder());
        entity.setStartedAt(now.minusNanos(Math.max(0L, result.durationMs()) * 1_000_000L));
        entity.setFinishedAt(now);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        runStepMapper.insert(entity);
        return responseMapper.toRunStepResult(entity);
    }

    private WebUiRunStepResult persistLocalRunnerStep(
            WebUiRunEntity run,
            Map<String, Object> stepSnapshot,
            Map<String, Object> stepResult,
            LocalDateTime fallbackFinishedAt
    ) {
        Long durationMs = longValue(stepResult.get("durationMs"));
        LocalDateTime finishedAt = fallbackFinishedAt;
        Long caseStepId = longValue(firstPresent(stepSnapshot.get("id"), stepSnapshot.get("caseStepId")));
        byte[] screenshotBytes = screenshotBytes(stepResult);
        WebUiRunArtifactEntity artifact = persistScreenshotArtifact(run, caseStepId, screenshotBytes, finishedAt);

        WebUiRunStepEntity entity = new WebUiRunStepEntity();
        entity.setRunId(run.getId());
        entity.setCaseStepId(caseStepId);
        entity.setStepName(firstText(stepSnapshot.get("stepName"), stepSnapshot.get("name"), stepResult.get("stepName"), stepResult.get("stepId")));
        entity.setStepType(firstText(stepSnapshot.get("stepType"), stepSnapshot.get("type"), stepResult.get("stepType")));
        entity.setStatus(toFormalStepStatus(stepResult.get("status")));
        entity.setLocatorType(stringValue(stepSnapshot.get("locatorType")));
        entity.setLocatorValue(stringValue(stepSnapshot.get("locatorValue")));
        entity.setInputValueSnapshot(stringValue(stepSnapshot.get("inputValue")));
        entity.setDurationMs(durationMs == null ? 0L : durationMs);
        entity.setErrorMessage(stringValue(stepResult.get("errorMessage")));
        entity.setScreenshotArtifactId(artifact == null ? null : artifact.getId());
        entity.setSortOrder(intValue(firstPresent(stepSnapshot.get("sortOrder"), mapValue(stepResult.get("extra")).get("sortOrder"))));
        entity.setStartedAt(finishedAt.minusNanos(Math.max(0L, entity.getDurationMs()) * 1_000_000L));
        entity.setFinishedAt(finishedAt);
        entity.setCreatedAt(finishedAt);
        entity.setUpdatedAt(finishedAt);
        runStepMapper.insert(entity);
        return responseMapper.toRunStepResult(entity);
    }

    private List<Map<String, Object>> buildFailedLocalRunnerStepResults(
            List<Map<String, Object>> stepSnapshots,
            String errorMessage
    ) {
        String message = errorMessage == null || errorMessage.isBlank() ? "本地 Runner 执行失败" : errorMessage;
        if (stepSnapshots.isEmpty()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("stepId", "case-run");
            result.put("status", FAILED);
            result.put("durationMs", 0);
            result.put("errorMessage", message);
            result.put("extra", Map.of("sortOrder", 1));
            return List.of(result);
        }
        List<Map<String, Object>> results = new ArrayList<>();
        for (int index = 0; index < stepSnapshots.size(); index++) {
            Map<String, Object> snapshot = stepSnapshots.get(index);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("stepId", firstText(snapshot.get("stepId"), snapshot.get("id"), String.valueOf(index + 1)));
            result.put("status", index == 0 ? FAILED : SKIPPED);
            result.put("durationMs", 0);
            result.put("errorMessage", index == 0 ? message : "前置步骤失败，当前步骤未执行");
            result.put("extra", Map.of("sortOrder", intValue(snapshot.get("sortOrder")) == null ? index + 1 : intValue(snapshot.get("sortOrder"))));
            results.add(result);
        }
        return results;
    }

    private WebUiRunArtifactEntity persistScreenshotArtifact(
            WebUiRunEntity run,
            WebUiCaseStepEntity step,
            byte[] screenshotBytes,
            LocalDateTime now
    ) {
        if (screenshotBytes == null || screenshotBytes.length == 0) {
            return null;
        }
        WebUiArtifactStorageService.StoredArtifact stored = artifactStorageService.storeScreenshot(
                run.getWorkspaceId(),
                run.getId(),
                step.getId(),
                screenshotBytes
        );
        WebUiRunArtifactEntity artifact = new WebUiRunArtifactEntity();
        artifact.setWorkspaceId(run.getWorkspaceId());
        artifact.setRunId(run.getId());
        artifact.setStepId(step.getId());
        artifact.setArtifactType("SCREENSHOT");
        artifact.setFileName(stored.fileName());
        artifact.setContentType(stored.contentType());
        artifact.setFileSize(stored.fileSize());
        artifact.setStoragePath(stored.storagePath());
        artifact.setCreatedAt(now);
        artifact.setUpdatedAt(now);
        runArtifactMapper.insert(artifact);
        return artifact;
    }

    private WebUiRunArtifactEntity persistScreenshotArtifact(
            WebUiRunEntity run,
            Long stepId,
            byte[] screenshotBytes,
            LocalDateTime now
    ) {
        if (screenshotBytes == null || screenshotBytes.length == 0) {
            return null;
        }
        WebUiArtifactStorageService.StoredArtifact stored = artifactStorageService.storeScreenshot(
                run.getWorkspaceId(),
                run.getId(),
                stepId,
                screenshotBytes
        );
        WebUiRunArtifactEntity artifact = new WebUiRunArtifactEntity();
        artifact.setWorkspaceId(run.getWorkspaceId());
        artifact.setRunId(run.getId());
        artifact.setStepId(stepId);
        artifact.setArtifactType("SCREENSHOT");
        artifact.setFileName(stored.fileName());
        artifact.setContentType(stored.contentType());
        artifact.setFileSize(stored.fileSize());
        artifact.setStoragePath(stored.storagePath());
        artifact.setCreatedAt(now);
        artifact.setUpdatedAt(now);
        runArtifactMapper.insert(artifact);
        return artifact;
    }

    private WebUiRunStepResult persistSkippedStep(Long runId, WebUiCaseStepEntity step) {
        LocalDateTime now = LocalDateTime.now();
        WebUiRunStepEntity entity = new WebUiRunStepEntity();
        entity.setRunId(runId);
        entity.setCaseStepId(step.getId());
        entity.setStepName(step.getStepName());
        entity.setStepType(step.getStepType());
        entity.setStatus(SKIPPED);
        entity.setLocatorType(step.getLocatorType());
        entity.setLocatorValue(step.getLocatorValue());
        entity.setInputValueSnapshot(step.getInputValue());
        entity.setDurationMs(0L);
        entity.setErrorMessage("Skipped because a previous step failed");
        entity.setSortOrder(step.getSortOrder());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        runStepMapper.insert(entity);
        return responseMapper.toRunStepResult(entity);
    }

    private WebUiBrowserRunner.StepExecutionResult findResult(
            WebUiCaseStepEntity step,
            List<WebUiBrowserRunner.StepExecutionResult> executionResults
    ) {
        return defaultList(executionResults).stream()
                .filter(result -> result != null && sameStep(step, result.step()))
                .findFirst()
                .orElse(null);
    }

    private boolean sameStep(WebUiCaseStepEntity expected, WebUiCaseStepEntity actual) {
        if (expected == null || actual == null) {
            return false;
        }
        if (expected.getId() != null && actual.getId() != null) {
            return expected.getId().equals(actual.getId());
        }
        return expected == actual;
    }

    private Map<String, Object> findLocalRunnerStepSnapshot(
            List<Map<String, Object>> stepSnapshots,
            Map<String, Object> stepResult
    ) {
        String stepId = stringValue(stepResult.get("stepId"));
        Integer sortOrder = intValue(mapValue(stepResult.get("extra")).get("sortOrder"));
        return stepSnapshots.stream()
                .filter(step -> {
                    String candidateStepId = firstText(step.get("stepId"), step.get("id"));
                    Integer candidateSortOrder = intValue(step.get("sortOrder"));
                    return (stepId != null && stepId.equals(candidateStepId))
                            || (sortOrder != null && sortOrder.equals(candidateSortOrder));
                })
                .findFirst()
                .orElse(Map.of());
    }

    private String toFormalStepStatus(Object value) {
        String normalized = stringValue(value);
        if ("SUCCESS".equals(normalized) || "PASSED".equals(normalized)) {
            return PASSED;
        }
        if ("SKIPPED".equals(normalized)) {
            return SKIPPED;
        }
        return FAILED;
    }

    private byte[] screenshotBytes(Map<String, Object> stepResult) {
        Map<String, Object> extra = mapValue(stepResult.get("extra"));
        String screenshotBase64 = stringValue(extra.get("screenshotBase64"));
        if (screenshotBase64 == null) {
            return null;
        }
        int commaIndex = screenshotBase64.indexOf(',');
        String raw = commaIndex >= 0 ? screenshotBase64.substring(commaIndex + 1) : screenshotBase64;
        try {
            return Base64.getDecoder().decode(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapValue(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> listMapValue(Object value) {
        return value instanceof List<?> list
                ? list.stream()
                .filter(Map.class::isInstance)
                .map(item -> (Map<String, Object>) item)
                .toList()
                : List.of();
    }

    private Object firstPresent(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = stringValue(value);
            if (text != null) {
                return text;
            }
        }
        return null;
    }

    private String stringValue(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isBlank() ? null : text;
    }

    private Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = stringValue(value);
        if (text == null) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer intValue(Object value) {
        Long number = longValue(value);
        return number == null ? null : number.intValue();
    }

    private List<WebUiCaseStepEntity> resolveRuntimeSteps(
            List<WebUiCaseStepEntity> steps,
            Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables
    ) {
        return defaultList(steps).stream()
                .map(step -> copyRuntimeStep(step, variables))
                .toList();
    }

    private WebUiCaseStepEntity copyRuntimeStep(
            WebUiCaseStepEntity source,
            Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables
    ) {
        WebUiCaseStepEntity step = new WebUiCaseStepEntity();
        step.setId(source.getId());
        step.setCaseId(source.getCaseId());
        step.setStepName(source.getStepName());
        step.setStepType(source.getStepType());
        step.setElementId(source.getElementId());
        step.setLocatorType(source.getLocatorType());
        step.setLocatorValue(executionContextSupport.replaceVariables(source.getLocatorValue(), variables));
        step.setLocatorContextJson(source.getLocatorContextJson());
        step.setInputValue(executionContextSupport.replaceVariables(source.getInputValue(), variables));
        step.setUploadArtifactJson(source.getUploadArtifactJson());
        step.setTimeoutMs(source.getTimeoutMs());
        step.setContinueOnFailure(source.getContinueOnFailure());
        step.setScreenshotPolicy(source.getScreenshotPolicy());
        step.setEnabled(source.getEnabled());
        step.setSortOrder(source.getSortOrder());
        return step;
    }

    private WebUiCaseEntity requireCase(Long id) {
        WebUiCaseEntity entity = caseMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("Web UI case not found");
        }
        return entity;
    }

    private WebUiRunEntity requireRun(Long id) {
        WebUiRunEntity entity = runMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("Web UI run not found");
        }
        return entity;
    }

    private WebUiRunBatchEntity requireBatch(Long id) {
        WebUiRunBatchEntity entity = runBatchMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("Web UI run batch not found");
        }
        return entity;
    }

    private List<WebUiCaseStepEntity> listEnabledSteps(Long caseId) {
        return caseStepMapper.selectList(new LambdaQueryWrapper<WebUiCaseStepEntity>()
                        .eq(WebUiCaseStepEntity::getCaseId, caseId)
                        .eq(WebUiCaseStepEntity::getEnabled, true)
                        .orderByAsc(WebUiCaseStepEntity::getSortOrder)
                        .orderByAsc(WebUiCaseStepEntity::getId));
    }

    private List<WebUiCaseStepEntity> buildDebugSteps(List<SaveWebUiCaseStepRequest> requests) {
        List<SaveWebUiCaseStepRequest> sortedRequests = defaultList(requests).stream()
                .filter(request -> request != null)
                .sorted(Comparator.comparingInt(request -> request.sortOrder() == null ? Integer.MAX_VALUE : request.sortOrder()))
                .toList();
        List<WebUiCaseStepEntity> steps = new ArrayList<>();
        int fallbackSortOrder = 1;
        for (SaveWebUiCaseStepRequest request : sortedRequests) {
            WebUiCaseStepEntity step = new WebUiCaseStepEntity();
            String stepType = normalizeStepType(request.stepType());
            String locatorType = blankToNull(request.locatorType());
            String locatorValue = blankToNull(request.locatorValue());
            String inputValue = blankToNull(request.inputValue());
            validateStepRequirements(stepType, locatorType, locatorValue, inputValue);
            step.setStepName(request.stepName().trim());
            step.setStepType(stepType);
            step.setLocatorType(locatorType);
            step.setLocatorValue(locatorValue);
            step.setLocatorContextJson(locatorContextSupport.write(request.framePath(), request.shadowPath()));
            step.setInputValue(inputValue);
            step.setTimeoutMs(normalizeStepTimeout(request.timeoutMs()));
            step.setContinueOnFailure(Boolean.TRUE.equals(request.continueOnFailure()));
            step.setScreenshotPolicy(normalizeScreenshotPolicy(request.screenshotPolicy()));
            step.setEnabled(request.enabled() == null || request.enabled());
            step.setSortOrder(request.sortOrder() == null ? fallbackSortOrder : request.sortOrder());
            steps.add(step);
            fallbackSortOrder++;
        }
        return steps;
    }

}
