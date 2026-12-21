package com.company.autoplatform.webuiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.NotFoundException;
import com.company.autoplatform.common.PageResponse;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeBrowserType;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeStepTimeout;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.CollectWebUiElementsRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.LocalRunnerCollectTaskCancelRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.LocalRunnerCollectTaskDegradeRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.LocalRunnerCollectTaskRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.LocalRunnerCollectTaskValidationTimeoutRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.LocalRunnerCollectValidationCommandRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.LocalRunnerCollectValidationCommandResponse;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.LocalRunnerCollectValidationResultRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectCandidate;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterDetail;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterDetailsResponse;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterLog;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterSummary;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectResponse;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectTaskListItem;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectTaskResponse;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectValidationTarget;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectValidationResult;

@Service
public class WebUiElementCollectService {

    private static final int MAX_CANDIDATES = 120;
    private static final long LOCAL_RUNNER_IDEMPOTENCY_WINDOW_SECONDS = 10;
    private static final Pattern CSS_IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_-]*$");

    private final WebUiElementAiEnhancer aiEnhancer;
    private final WebUiLocatorSupport locatorSupport;
    private final WebUiElementCollectTaskMapper collectTaskMapper;
    private final WorkspaceService workspaceService;
    private final ObjectMapper objectMapper;
    private final Executor collectTaskExecutor;
    private final LocalRunnerCollectValidationTokenService validationTokenService;
    private final WebUiElementHtmlCollector htmlCollector;

    public WebUiElementCollectService(WebUiElementAiEnhancer aiEnhancer) {
        this(aiEnhancer, null, null, null, new ObjectMapper(), Runnable::run, null, new WebUiElementHtmlCollector(aiEnhancer, null));
    }

    @Autowired
    public WebUiElementCollectService(
            WebUiElementAiEnhancer aiEnhancer,
            WebUiLocatorSupport locatorSupport,
            WebUiElementCollectTaskMapper collectTaskMapper,
            WorkspaceService workspaceService,
            ObjectMapper objectMapper,
            LocalRunnerCollectValidationTokenService validationTokenService,
            WebUiElementHtmlCollector htmlCollector
    ) {
        this(aiEnhancer, locatorSupport, collectTaskMapper, workspaceService, objectMapper,
                ForkJoinPool.commonPool(), validationTokenService, htmlCollector);
    }

    WebUiElementCollectService(
            WebUiElementAiEnhancer aiEnhancer,
            WebUiLocatorSupport locatorSupport,
            WebUiElementCollectTaskMapper collectTaskMapper,
            WorkspaceService workspaceService,
            ObjectMapper objectMapper,
            Executor collectTaskExecutor,
            LocalRunnerCollectValidationTokenService validationTokenService,
            WebUiElementHtmlCollector htmlCollector
    ) {
        this.aiEnhancer = aiEnhancer;
        this.locatorSupport = locatorSupport;
        this.collectTaskMapper = collectTaskMapper;
        this.workspaceService = workspaceService;
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper;
        this.collectTaskExecutor = collectTaskExecutor == null ? Runnable::run : collectTaskExecutor;
        this.validationTokenService = validationTokenService;
        this.htmlCollector = htmlCollector == null ? new WebUiElementHtmlCollector(aiEnhancer, locatorSupport) : htmlCollector;
    }

    public WebUiElementCollectResponse collect(CollectWebUiElementsRequest request) {
        if (request.providerConnectionId() == null || blankToNull(request.modelName()) == null) {
            throw new BadRequestException("请选择 AI 采集模型");
        }
        String htmlText = blankToNull(request.htmlText());
        if (htmlText != null) {
            return htmlCollector.collectFromHtml(htmlText, htmlCollector.normalizeScope(request.scope()), "HTML", request, null);
        }

        String pageUrl = blankToNull(request.pageUrl());
        if (pageUrl == null) {
            throw new BadRequestException("页面 URL 或 HTML / DOM 内容不能为空");
        }
        return collectFromPage(pageUrl, request);
    }

    public WebUiElementCollectTaskResponse createLocalRunnerTask(String workspaceCode, LocalRunnerCollectTaskRequest request) {
        ensureTaskDependencies();
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity existingTask = findRecentReusableLocalRunnerTask(workspace.getId(), request);
        if (existingTask != null) {
            List<WebUiElementCollectCandidate> existingCandidates = readCandidates(existingTask.getCandidatesJson());
            WebUiElementCollectFilterSummary existingFilterSummary = readFilterSummary(existingTask.getFilterSummaryJson(), existingCandidates.size());
            return toTaskResponse(existingTask, existingCandidates, existingFilterSummary);
        }

        LocalDateTime now = LocalDateTime.now();
        int rawCount = request.rawCount() == null ? request.candidates() == null ? 0 : request.candidates().size() : Math.max(request.rawCount(), 0);

        WebUiElementCollectTaskEntity entity = new WebUiElementCollectTaskEntity();
        entity.setWorkspaceId(workspace.getId());
        entity.setRunnerId(blankToNull(request.runnerId()));
        entity.setSessionId(blankToNull(request.sessionId()));
        entity.setStatus("UPLOADED");
        entity.setSource("LOCAL_RUNNER_STATIC");
        entity.setActualUrl(blankToNull(request.actualUrl()));
        entity.setPageTitle(blankToNull(request.pageTitle()));
        entity.setModuleId(request.moduleId());
        entity.setPageId(request.pageId());
        entity.setPageName(blankToNull(request.pageName()));
        entity.setAiModelConfigId(request.providerConnectionId());
        entity.setAiModelName(blankToNull(request.modelName()));
        entity.setRawCount(rawCount);
        entity.setFinalCount(0);
        entity.setSnapshotJson(writeJson(request));
        entity.setCandidatesJson(writeJson(List.of()));
        entity.setFilterSummaryJson(writeJson(new WebUiElementCollectFilterSummary(rawCount, 0, 0, 0, 0)));
        entity.setFilterDetailsJson(writeJson(List.of()));
        entity.setCollectMessage("本地 Runner 页面素材已上传，等待后端处理");
        entity.setGlobalScreenshotBase64(blankToNull(request.screenshotBase64()));
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setCompletedAt(null);
        collectTaskMapper.insert(entity);

        scheduleLocalRunnerTaskProcessing(entity.getId(), request, SecurityContextHolder.getContext().getAuthentication());

        return toTaskResponse(entity, List.of(), readFilterSummary(entity.getFilterSummaryJson(), 0));
    }

    public WebUiElementCollectTaskResponse getLocalRunnerTask(String workspaceCode, Long taskId) {
        ensureTaskDependencies();
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WorkspaceEntity workspace = workspaceService.requireReadableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());
        List<WebUiElementCollectCandidate> candidates = readCandidates(entity.getCandidatesJson());
        WebUiElementCollectFilterSummary filterSummary = readFilterSummary(entity.getFilterSummaryJson(), candidates.size());
        return toTaskResponse(entity, candidates, filterSummary);
    }

    public PageResponse<WebUiElementCollectTaskListItem> listLocalRunnerTasks(
            String workspaceCode,
            String keyword,
            String status,
            Integer pageNo,
            Integer pageSize
    ) {
        ensureTaskDependencies();
        WorkspaceEntity workspace = workspaceService.requireReadableWorkspace(workspaceCode);
        LambdaQueryWrapper<WebUiElementCollectTaskEntity> query = new LambdaQueryWrapper<WebUiElementCollectTaskEntity>()
                .eq(WebUiElementCollectTaskEntity::getWorkspaceId, workspace.getId());
        String trimmedKeyword = blankToNull(keyword);
        if (trimmedKeyword != null) {
            Long keywordId = parseLongOrNull(trimmedKeyword);
            query.and(wrapper -> {
                wrapper.like(WebUiElementCollectTaskEntity::getPageTitle, trimmedKeyword)
                        .or()
                        .like(WebUiElementCollectTaskEntity::getPageName, trimmedKeyword)
                        .or()
                        .like(WebUiElementCollectTaskEntity::getActualUrl, trimmedKeyword);
                if (keywordId != null) {
                    wrapper.or().eq(WebUiElementCollectTaskEntity::getId, keywordId);
                }
            });
        }
        String normalizedStatus = blankToNull(status);
        if (normalizedStatus != null) {
            query.eq(WebUiElementCollectTaskEntity::getStatus, normalizedStatus.toUpperCase(Locale.ROOT));
        }

        long safePageNo = pageNo == null || pageNo <= 0 ? 1 : pageNo;
        long safePageSize = pageSize == null || pageSize <= 0 ? 10 : pageSize;
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<WebUiElementCollectTaskEntity> page = collectTaskMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(safePageNo, safePageSize),
                query.orderByDesc(WebUiElementCollectTaskEntity::getId)
        );
        List<WebUiElementCollectTaskListItem> items = page.getRecords().stream()
                .map(this::toTaskListItem)
                .toList();
        return PageResponse.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public void deleteLocalRunnerTask(String workspaceCode, Long taskId) {
        ensureTaskDependencies();
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());
        if (!isTerminalStatus(entity.getStatus())) {
            throw new BadRequestException("采集任务仍在处理中，请先取消任务后再删除");
        }
        collectTaskMapper.deleteById(taskId);
    }

    public WebUiElementCollectFilterDetailsResponse getLocalRunnerTaskFilterDetails(String workspaceCode, Long taskId) {
        ensureTaskDependencies();
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WorkspaceEntity workspace = workspaceService.requireReadableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());
        return new WebUiElementCollectFilterDetailsResponse(
                entity.getId(),
                readFilterDetails(entity.getFilterDetailsJson())
        );
    }

    public LocalRunnerCollectValidationCommandResponse getLocalRunnerValidationCommand(
            String workspaceCode,
            Long taskId,
            LocalRunnerCollectValidationCommandRequest request
    ) {
        ensureTaskDependencies();
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());
        String runnerId = blankToNull(request == null ? null : request.runnerId());
        String sessionId = blankToNull(request == null ? null : request.sessionId());
        String currentUrl = blankToNull(request == null ? null : request.currentUrl());
        reconcileLocalRunnerTaskBinding(entity, runnerId, sessionId, currentUrl, false);

        List<WebUiElementCollectCandidate> candidates = readCandidates(entity.getCandidatesJson());
        if (isTerminalStatus(entity.getStatus())) {
            return validationCommand(entity, false, "采集任务已结束，无法领取真机验证指令", List.of());
        }
        String status = blankToNull(entity.getStatus());
        if (!"WAITING_LOCAL_VALIDATION".equals(status) && !"VALIDATING".equals(status)) {
            return validationCommand(entity, false, "采集任务尚未进入真机验证阶段", List.of());
        }
        List<WebUiElementCollectValidationTarget> locators = buildRequestedValidationTargets(request, candidates);
        if (locators.isEmpty()) {
            return validationCommand(entity, false, "当前采集任务没有可验证定位器", List.of());
        }
        if ("WAITING_LOCAL_VALIDATION".equals(status)) {
            LocalDateTime now = LocalDateTime.now();
            entity.setStatus("VALIDATING");
            entity.setCollectMessage("本地 Runner 已领取真机验证指令，正在等待验证结果");
            entity.setUpdatedAt(now);
            collectTaskMapper.updateById(entity);
        }
        return validationCommand(entity, true, null, locators);
    }

    public LocalRunnerCollectValidationCommandResponse getLocalRunnerValidationCommandForRunner(
            Long taskId,
            String authorization,
            LocalRunnerCollectValidationCommandRequest request
    ) {
        ensureTaskDependencies();
        requireValidPublicValidationToken(taskId, authorization, request == null ? null : request.runnerId());
        WebUiElementCollectTaskEntity entity = requireTaskForRunner(
                taskId,
                request == null ? null : request.runnerId(),
                request == null ? null : request.sessionId(),
                request == null ? null : request.currentUrl()
        );
        return prepareLocalRunnerValidationCommand(entity, request);
    }

    public String issueLocalRunnerCollectValidationToken(String workspaceCode, Long taskId) {
        ensureTaskDependencies();
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());
        String runnerId = blankToNull(entity.getRunnerId());
        if (runnerId == null) {
            throw new BadRequestException("采集任务未绑定 Runner，无法签发验证凭据");
        }
        return validationTokenService.issue(taskId, runnerId);
    }

    public WebUiElementCollectTaskResponse submitLocalRunnerValidationResults(
            String workspaceCode,
            Long taskId,
            LocalRunnerCollectValidationResultRequest request
    ) {
        ensureTaskDependencies();
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());

        List<WebUiElementCollectCandidate> candidates = readCandidates(entity.getCandidatesJson());
        if (isTerminalStatus(entity.getStatus())) {
            WebUiElementCollectFilterSummary filterSummary = readFilterSummary(entity.getFilterSummaryJson(), candidates.size());
            return toTaskResponse(entity, candidates, filterSummary);
        }
        List<WebUiElementCollectCandidate> mergedCandidates = mergeValidationResults(candidates, request == null ? null : request.results());
        WebUiElementCollectFilterSummary filterSummary = readFilterSummary(entity.getFilterSummaryJson(), mergedCandidates.size());
        LocalDateTime now = LocalDateTime.now();
        entity.setStatus("COMPLETED");
        entity.setCandidatesJson(writeJson(mergedCandidates));
        entity.setFinalCount(mergedCandidates.size());
        entity.setUpdatedAt(now);
        entity.setCompletedAt(now);
        collectTaskMapper.updateById(entity);

        return toTaskResponse(entity, mergedCandidates, filterSummary);
    }

    public WebUiElementCollectTaskResponse submitLocalRunnerValidationResultsForRunner(
            Long taskId,
            String authorization,
            LocalRunnerCollectValidationResultRequest request
    ) {
        ensureTaskDependencies();
        requireValidPublicValidationToken(taskId, authorization, request == null ? null : request.runnerId());
        WebUiElementCollectTaskEntity entity = requireTaskForRunner(taskId, request == null ? null : request.runnerId(), request == null ? null : request.sessionId(), null);
        List<WebUiElementCollectCandidate> candidates = readCandidates(entity.getCandidatesJson());
        WebUiElementCollectFilterSummary filterSummary = readFilterSummary(entity.getFilterSummaryJson(), candidates.size());
        if (isTerminalStatus(entity.getStatus())) {
            return toTaskResponse(entity, candidates, filterSummary);
        }
        List<WebUiElementCollectCandidate> mergedCandidates = mergeValidationResults(candidates, request == null ? null : request.results());
        LocalDateTime now = LocalDateTime.now();
        entity.setStatus("COMPLETED");
        entity.setCandidatesJson(writeJson(mergedCandidates));
        entity.setFinalCount(mergedCandidates.size());
        entity.setUpdatedAt(now);
        entity.setCompletedAt(now);
        collectTaskMapper.updateById(entity);
        return toTaskResponse(entity, mergedCandidates, filterSummary);
    }

    private void requireValidPublicValidationToken(Long taskId, String authorization, String runnerId) {
        String prefix = "Bearer ";
        if (authorization == null || !authorization.regionMatches(true, 0, prefix, 0, prefix.length())) {
            throw new BadCredentialsException("Runner validation token is invalid or expired");
        }
        String token = authorization.substring(prefix.length()).trim();
        if (validationTokenService == null || !validationTokenService.isValid(token, taskId, blankToNull(runnerId))) {
            throw new BadCredentialsException("Runner validation token is invalid or expired");
        }
    }

    public WebUiElementCollectTaskResponse degradeLocalRunnerTask(
            String workspaceCode,
            Long taskId,
            LocalRunnerCollectTaskDegradeRequest request
    ) {
        ensureTaskDependencies();
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());

        List<WebUiElementCollectCandidate> candidates = readCandidates(entity.getCandidatesJson());
        WebUiElementCollectFilterSummary filterSummary = readFilterSummary(entity.getFilterSummaryJson(), candidates.size());
        if (isTerminalStatus(entity.getStatus())) {
            return toTaskResponse(entity, candidates, filterSummary);
        }
        LocalDateTime now = LocalDateTime.now();
        String reason = blankToNull(request == null ? null : request.reason());
        if (reason == null) {
            reason = "Runner 真机验证失败，已降级为未验证候选";
        }

        entity.setStatus("DEGRADED");
        entity.setErrorMessage(reason);
        entity.setUpdatedAt(now);
        entity.setCompletedAt(now);
        collectTaskMapper.updateById(entity);

        return toTaskResponse(entity, candidates, filterSummary);
    }

    public WebUiElementCollectTaskResponse cancelLocalRunnerTask(
            String workspaceCode,
            Long taskId,
            LocalRunnerCollectTaskCancelRequest request
    ) {
        ensureTaskDependencies();
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(workspaceCode);
        WebUiElementCollectTaskEntity entity = requireTask(taskId, workspace.getId());
        List<WebUiElementCollectCandidate> candidates = readCandidates(entity.getCandidatesJson());
        WebUiElementCollectFilterSummary filterSummary = readFilterSummary(entity.getFilterSummaryJson(), candidates.size());
        if (isTerminalStatus(entity.getStatus())) {
            return toTaskResponse(entity, candidates, filterSummary);
        }

        String reason = blankToNull(request == null ? null : request.reason());
        if (reason == null) {
            reason = "用户取消采集任务";
        }
        LocalDateTime now = LocalDateTime.now();
        entity.setStatus("CANCELED");
        entity.setErrorMessage(reason);
        entity.setUpdatedAt(now);
        entity.setCompletedAt(now);
        collectTaskMapper.updateById(entity);

        return toTaskResponse(entity, candidates, filterSummary);
    }

    public WebUiElementCollectTaskResponse timeoutLocalRunnerValidation(
            String workspaceCode,
            Long taskId,
            LocalRunnerCollectTaskValidationTimeoutRequest request
    ) {
        String reason = blankToNull(request == null ? null : request.reason());
        if (reason == null) {
            reason = "Runner 真机验证超时，已降级为未验证候选";
        }
        return degradeLocalRunnerTask(workspaceCode, taskId, new LocalRunnerCollectTaskDegradeRequest(reason));
    }

    private void scheduleLocalRunnerTaskProcessing(Long taskId, LocalRunnerCollectTaskRequest request, Authentication authentication) {
        collectTaskExecutor.execute(() -> {
            try {
                SecurityContextHolder.getContext().setAuthentication(authentication);
                processLocalRunnerTaskAsync(taskId, request);
            } finally {
                SecurityContextHolder.clearContext();
            }
        });
    }

    private void processLocalRunnerTaskAsync(Long taskId, LocalRunnerCollectTaskRequest request) {
        try {
            updateTaskStatus(taskId, "RULE_CLEANING", "后端正在进行规则过滤、去重和稳定性评分");
            LocalRunnerCandidateProcessResult processResult = processLocalRunnerCandidates(request.candidates());
            if (isTaskCanceled(taskId)) {
                return;
            }

            updateTaskStatus(taskId, "AI_ANALYZING", "后端正在执行 AI 命名、分组和解释增强");
            WebUiElementAiEnhancer.Result aiResult = enhanceLocalRunnerCandidates(processResult.candidates(), request);
            List<WebUiElementCollectCandidate> candidates = aiResult.candidates();
            if (isTaskCanceled(taskId)) {
                return;
            }

            WebUiElementCollectTaskEntity entity = collectTaskMapper.selectById(taskId);
            if (entity == null || isTerminalStatus(entity.getStatus())) {
                return;
            }

            LocalDateTime now = LocalDateTime.now();
            entity.setStatus(candidates.isEmpty() ? "COMPLETED" : "WAITING_LOCAL_VALIDATION");
            entity.setCandidatesJson(writeJson(candidates));
            entity.setFilterSummaryJson(writeJson(processResult.filterSummary()));
            entity.setFilterDetailsJson(writeJson(processResult.filterDetails()));
            entity.setCollectMessage(collectMessage(aiResult));
            entity.setFinalCount(candidates.size());
            entity.setUpdatedAt(now);
            entity.setCompletedAt(candidates.isEmpty() ? now : null);
            collectTaskMapper.updateById(entity);
        } catch (RuntimeException exception) {
            failLocalRunnerTask(taskId, "采集任务处理失败：" + htmlCollector.readableError(exception));
        }
    }

    private void updateTaskStatus(Long taskId, String status, String message) {
        WebUiElementCollectTaskEntity entity = collectTaskMapper.selectById(taskId);
        if (entity == null || isTerminalStatus(entity.getStatus())) {
            return;
        }
        entity.setStatus(status);
        entity.setCollectMessage(message);
        entity.setUpdatedAt(LocalDateTime.now());
        collectTaskMapper.updateById(entity);
    }

    private boolean isTaskCanceled(Long taskId) {
        WebUiElementCollectTaskEntity entity = collectTaskMapper.selectById(taskId);
        return entity == null || "CANCELED".equals(blankToNull(entity.getStatus()));
    }

    private void failLocalRunnerTask(Long taskId, String message) {
        WebUiElementCollectTaskEntity entity = collectTaskMapper.selectById(taskId);
        if (entity == null || isTerminalStatus(entity.getStatus())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        entity.setStatus("FAILED");
        entity.setErrorMessage(message);
        entity.setCollectMessage(message);
        entity.setUpdatedAt(now);
        entity.setCompletedAt(now);
        collectTaskMapper.updateById(entity);
    }

    private WebUiElementCollectResponse collectFromPage(String pageUrl, CollectWebUiElementsRequest request) {
        try (Playwright playwright = Playwright.create();
             Browser browser = htmlCollector.browserType(playwright, request.browserType())
                     .launch(new BrowserType.LaunchOptions().setHeadless(request.headless() == null || request.headless()));
             BrowserContext browserContext = browser.newContext()) {
            browserContext.setDefaultTimeout(normalizeStepTimeout(request.timeoutMs()));
            Page page = browserContext.newPage();
            page.navigate(pageUrl, new Page.NavigateOptions()
                    .setWaitUntil(com.microsoft.playwright.options.WaitUntilState.DOMCONTENTLOADED));
            return htmlCollector.collectFromHtml(page.content(), htmlCollector.normalizeScope(request.scope()), "PLAYWRIGHT", request, page);
        } catch (RuntimeException exception) {
            throw new BadRequestException("页面采集失败：" + htmlCollector.readableError(exception));
        }
    }

    private LocalRunnerCandidateProcessResult processLocalRunnerCandidates(List<WebUiElementCollectCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            WebUiElementCollectFilterSummary summary = new WebUiElementCollectFilterSummary(0, 0, 0, 0, 0);
            return new LocalRunnerCandidateProcessResult(List.of(), summary, List.of());
        }
        int emptyLocatorCount = 0;
        int duplicateCount = 0;
        int lowStabilityCount = 0;
        List<WebUiElementCollectFilterDetail> filterDetails = new ArrayList<>();
        Map<String, WebUiElementCollectCandidate> deduped = new LinkedHashMap<>();
        for (WebUiElementCollectCandidate candidate : candidates) {
            String locatorType = blankToNull(candidate.locatorType());
            String locatorValue = blankToNull(candidate.locatorValue());
            if (locatorType == null || locatorValue == null) {
                emptyLocatorCount += 1;
                filterDetails.add(filterDetail("EMPTY_LOCATOR", "空定位候选已过滤", false, candidate, filterDetails.size()));
                continue;
            }
            int confidence = normalizedConfidence(candidate.confidence());
            if (confidence < 60) {
                lowStabilityCount += 1;
                filterDetails.add(filterDetail("LOW_STABILITY", "低稳定性候选已过滤", true, candidate, filterDetails.size()));
                continue;
            }
            String key = htmlCollector.locatorKey(locatorType, locatorValue);
            if (key == null || deduped.containsKey(key)) {
                duplicateCount += 1;
                filterDetails.add(filterDetail("DUPLICATE_LOCATOR", "重复定位器候选已合并", true, candidate, filterDetails.size()));
                continue;
            }
            deduped.put(key, normalizeLocalRunnerCandidate(candidate, confidence));
        }
        List<WebUiElementCollectCandidate> result = deduped.values().stream()
                .sorted(Comparator.comparing(WebUiElementCollectCandidate::confidence).reversed())
                .limit(MAX_CANDIDATES)
                .toList();
        WebUiElementCollectFilterSummary summary = new WebUiElementCollectFilterSummary(
                candidates.size(),
                emptyLocatorCount,
                duplicateCount,
                lowStabilityCount,
                result.size()
        );
        return new LocalRunnerCandidateProcessResult(result, summary, filterDetails);
    }

    private WebUiElementAiEnhancer.Result enhanceLocalRunnerCandidates(
            List<WebUiElementCollectCandidate> candidates,
            LocalRunnerCollectTaskRequest request
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return WebUiElementAiEnhancer.Result.enhanced(List.of(), "本地 Runner 未生成可增强候选");
        }
        CollectWebUiElementsRequest aiRequest = new CollectWebUiElementsRequest(
                blankToNull(request.actualUrl()),
                null,
                request.moduleId(),
                request.pageId(),
                blankToNull(request.pageName()),
                "AI",
                null,
                null,
                blankToNull(request.scope()),
                null,
                null,
                null,
                null,
                null,
                request.providerConnectionId(),
                request.modelName()
        );
        return aiEnhancer.enhance(candidates, aiRequest, "LOCAL_RUNNER_STATIC");
    }

    private String collectMessage(WebUiElementAiEnhancer.Result aiResult) {
        if (aiResult == null) {
            return null;
        }
        if (aiResult.enhanced()) {
            return aiResult.message();
        }
        String fallbackReason = blankToNull(aiResult.fallbackReason());
        return fallbackReason == null ? aiResult.message() : fallbackReason;
    }

    private WebUiElementCollectCandidate normalizeLocalRunnerCandidate(WebUiElementCollectCandidate candidate, int confidence) {
        WebUiElementCollectCandidate normalized = new WebUiElementCollectCandidate(
                htmlCollector.normalizeStandardGroupName(candidate.groupName()),
                candidate.elementName(),
                candidate.locatorType(),
                candidate.locatorValue(),
                candidate.framePath(),
                candidate.shadowPath(),
                candidate.locatorCandidates(),
                confidence,
                candidate.reason(),
                candidate.tagName(),
                candidate.elementType(),
                candidate.text(),
                candidate.placeholder(),
                candidate.ariaLabel(),
                candidate.labelText(),
                candidate.nearbyHeading(),
                candidate.businessMeaning(),
                candidate.recommendedToSave(),
                candidate.notRecommendedReason(),
                candidate.maintenanceSuggestion(),
                candidate.stabilityNote(),
                candidate.validationStatus(),
                candidate.matchCount(),
                candidate.validationMessage(),
                candidate.screenshotBase64(),
                candidate.candidateSource(),
                candidate.saveBlockedReason()
        );
        return htmlCollector.copyCandidate(
                normalized,
                "UNVERIFIED",
                null,
                "静态生成，尚未经过 Runner 真机验证",
                candidate.screenshotBase64(),
                candidate.recommendedToSave() == null || candidate.recommendedToSave(),
                candidate.notRecommendedReason(),
                "STATIC_RULE",
                candidate.saveBlockedReason()
        );
    }

    private List<WebUiElementCollectCandidate> mergeValidationResults(
            List<WebUiElementCollectCandidate> candidates,
            List<WebUiElementCollectValidationResult> results
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        if (results == null || results.isEmpty()) {
            return candidates;
        }
        Map<String, WebUiElementCollectValidationResult> resultMap = new LinkedHashMap<>();
        for (WebUiElementCollectValidationResult result : results) {
            String key = htmlCollector.locatorKey(result.locatorType(), result.locatorValue());
            if (key != null) {
                resultMap.put(key, result);
            }
        }
        return candidates.stream()
                .map(candidate -> mergeValidationResult(candidate, resultMap.get(htmlCollector.locatorKey(candidate.locatorType(), candidate.locatorValue()))))
                .toList();
    }

    private List<WebUiElementCollectValidationTarget> buildValidationTargets(List<WebUiElementCollectCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        Map<String, WebUiElementCollectValidationTarget> targets = new LinkedHashMap<>();
        for (WebUiElementCollectCandidate candidate : candidates) {
            String locatorType = blankToNull(candidate.locatorType());
            String locatorValue = blankToNull(candidate.locatorValue());
            String key = htmlCollector.locatorKey(locatorType, locatorValue);
            if (key != null && !targets.containsKey(key)) {
                targets.put(key, new WebUiElementCollectValidationTarget(locatorType, locatorValue, candidate.framePath(), candidate.shadowPath()));
            }
        }
        return new ArrayList<>(targets.values());
    }

    private List<WebUiElementCollectValidationTarget> buildRequestedValidationTargets(
            LocalRunnerCollectValidationCommandRequest request,
            List<WebUiElementCollectCandidate> candidates
    ) {
        if (request == null || request.locators() == null || request.locators().isEmpty()) {
            return buildValidationTargets(candidates);
        }
        Map<String, WebUiElementCollectValidationTarget> targets = new LinkedHashMap<>();
        for (WebUiElementCollectValidationTarget item : request.locators()) {
            if (item == null) {
                continue;
            }
            String locatorType = blankToNull(item.locatorType());
            String locatorValue = blankToNull(item.locatorValue());
            String key = htmlCollector.locatorKey(locatorType, locatorValue);
            if (key != null && !targets.containsKey(key)) {
                targets.put(key, new WebUiElementCollectValidationTarget(locatorType, locatorValue, item.framePath(), item.shadowPath()));
            }
        }
        return new ArrayList<>(targets.values());
    }

    private LocalRunnerCollectValidationCommandResponse validationCommand(
            WebUiElementCollectTaskEntity entity,
            boolean runnable,
            String reason,
            List<WebUiElementCollectValidationTarget> locators
    ) {
        return new LocalRunnerCollectValidationCommandResponse(
                entity.getId(),
                entity.getStatus(),
                runnable,
                reason,
                entity.getRunnerId(),
                entity.getSessionId(),
                locators == null ? List.of() : locators
        );
    }

    private WebUiElementCollectCandidate mergeValidationResult(
            WebUiElementCollectCandidate candidate,
            WebUiElementCollectValidationResult result
    ) {
        if (result == null) {
            return candidate;
        }
        String status = normalizeValidationStatus(result.validationStatus(), result.matchCount());
        String message = blankToNull(result.validationMessage());
        if (message == null) {
            message = "PASSED".equals(status) ? "真机验证通过" : "真机验证未通过";
        }
        boolean passed = "PASSED".equals(status);
        return htmlCollector.copyCandidate(
                candidate,
                status,
                result.matchCount() == null ? 0 : Math.max(result.matchCount(), 0),
                message,
                blankToNull(result.screenshotBase64()) == null ? candidate.screenshotBase64() : result.screenshotBase64(),
                passed,
                passed ? null : "真机验证未通过，暂不建议保存",
                candidate.candidateSource(),
                passed ? null : "真机验证未通过，暂不建议保存"
        );
    }

    private String normalizeValidationStatus(String validationStatus, Integer matchCount) {
        String normalized = blankToNull(validationStatus);
        if ("PASSED".equals(normalized) || "FAILED".equals(normalized) || "MULTIPLE".equals(normalized)) {
            return normalized;
        }
        int count = matchCount == null ? 0 : matchCount;
        if (count == 1) {
            return "PASSED";
        }
        if (count > 1) {
            return "MULTIPLE";
        }
        return "FAILED";
    }

    private int normalizedConfidence(Integer confidence) {
        if (confidence == null) {
            return 0;
        }
        return Math.max(0, Math.min(100, confidence));
    }

    private WebUiElementCollectTaskResponse toTaskResponse(
            WebUiElementCollectTaskEntity entity,
            List<WebUiElementCollectCandidate> candidates,
            WebUiElementCollectFilterSummary filterSummary
    ) {
        return new WebUiElementCollectTaskResponse(
                entity.getId(),
                entity.getStatus(),
                collectCurrentStage(entity.getStatus()),
                collectProgressPercent(entity.getStatus()),
                entity.getSource(),
                entity.getRunnerId(),
                entity.getSessionId(),
                entity.getActualUrl(),
                entity.getPageTitle(),
                entity.getAiModelConfigId(),
                entity.getAiModelName(),
                entity.getRawCount(),
                entity.getFinalCount(),
                entity.getGlobalScreenshotBase64(),
                filterSummary,
                buildFilterLogs(filterSummary, entity),
                candidates,
                blankToNull(entity.getErrorMessage()) == null
                        ? defaultCollectMessage(entity)
                        : entity.getErrorMessage(),
                entity.getCreatedAt(),
                entity.getCompletedAt()
        );
    }

    private WebUiElementCollectTaskListItem toTaskListItem(WebUiElementCollectTaskEntity entity) {
        CollectTaskValidationSummary validationSummary = summarizeTaskValidation(readCandidates(entity.getCandidatesJson()));
        return new WebUiElementCollectTaskListItem(
                entity.getId(),
                entity.getStatus(),
                collectCurrentStage(entity.getStatus()),
                collectProgressPercent(entity.getStatus()),
                entity.getSource(),
                entity.getRunnerId(),
                entity.getSessionId(),
                entity.getActualUrl(),
                entity.getPageTitle(),
                entity.getModuleId(),
                entity.getPageId(),
                entity.getPageName(),
                entity.getAiModelConfigId(),
                entity.getAiModelName(),
                entity.getRawCount(),
                entity.getFinalCount(),
                validationSummary.passedCount(),
                validationSummary.failedCount(),
                validationSummary.multipleCount(),
                validationSummary.unverifiedCount(),
                validationSummary.screenshotEvidenceCount(),
                blankToNull(entity.getErrorMessage()) == null
                        ? defaultCollectMessage(entity)
                        : entity.getErrorMessage(),
                entity.getCreatedAt(),
                entity.getCompletedAt()
        );
    }

    private CollectTaskValidationSummary summarizeTaskValidation(List<WebUiElementCollectCandidate> candidates) {
        int passedCount = 0;
        int failedCount = 0;
        int multipleCount = 0;
        int unverifiedCount = 0;
        int screenshotEvidenceCount = 0;
        for (WebUiElementCollectCandidate candidate : candidates) {
            String validationStatus = blankToNull(candidate.validationStatus());
            if ("PASSED".equals(validationStatus)) {
                passedCount += 1;
            } else if ("FAILED".equals(validationStatus)) {
                failedCount += 1;
            } else if ("MULTIPLE".equals(validationStatus)) {
                multipleCount += 1;
            } else {
                unverifiedCount += 1;
            }
            if (blankToNull(candidate.screenshotBase64()) != null) {
                screenshotEvidenceCount += 1;
            }
        }
        return new CollectTaskValidationSummary(
                passedCount,
                failedCount,
                multipleCount,
                unverifiedCount,
                screenshotEvidenceCount
        );
    }

    private record CollectTaskValidationSummary(
            int passedCount,
            int failedCount,
            int multipleCount,
            int unverifiedCount,
            int screenshotEvidenceCount
    ) {
    }

    private Long parseLongOrNull(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String defaultCollectMessage(WebUiElementCollectTaskEntity entity) {
        String collectMessage = blankToNull(entity.getCollectMessage());
        if (collectMessage != null) {
            return collectMessage;
        }
        return "本地 Runner 静态采集完成，候选尚未经过真机验证";
    }

    private String collectCurrentStage(String status) {
        String normalized = blankToNull(status);
        if ("FAILED".equals(normalized)) {
            return "FAILED";
        }
        if ("CANCELED".equals(normalized)) {
            return "LOCAL_VALIDATE";
        }
        if ("DEGRADED".equals(normalized)) {
            return "LOCAL_VALIDATE";
        }
        if ("WAITING_LOCAL_VALIDATION".equals(normalized) || "VALIDATING".equals(normalized)) {
            return "LOCAL_VALIDATE";
        }
        if ("AI_ANALYZING".equals(normalized)) {
            return "AI_ANALYZE";
        }
        if ("RULE_CLEANING".equals(normalized) || "PROCESSING".equals(normalized)) {
            return "RULE_CLEAN";
        }
        if ("UPLOADED".equals(normalized) || "PENDING".equals(normalized)) {
            return "UPLOAD_SNAPSHOT";
        }
        return "FINALIZE";
    }

    private Integer collectProgressPercent(String status) {
        String normalized = blankToNull(status);
        if ("FAILED".equals(normalized)) {
            return 100;
        }
        if ("CANCELED".equals(normalized)) {
            return 100;
        }
        if ("DEGRADED".equals(normalized)) {
            return 80;
        }
        if ("WAITING_LOCAL_VALIDATION".equals(normalized) || "VALIDATING".equals(normalized)) {
            return 75;
        }
        if ("AI_ANALYZING".equals(normalized)) {
            return 55;
        }
        if ("RULE_CLEANING".equals(normalized) || "PROCESSING".equals(normalized)) {
            return 40;
        }
        if ("UPLOADED".equals(normalized) || "PENDING".equals(normalized)) {
            return 10;
        }
        return 100;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("采集快照序列化失败");
        }
    }

    private WebUiElementCollectTaskEntity findRecentReusableLocalRunnerTask(Long workspaceId, LocalRunnerCollectTaskRequest request) {
        String runnerId = blankToNull(request.runnerId());
        String sessionId = blankToNull(request.sessionId());
        String actualUrl = blankToNull(request.actualUrl());
        if (runnerId == null || sessionId == null || actualUrl == null) {
            return null;
        }
        LocalDateTime since = LocalDateTime.now().minusSeconds(LOCAL_RUNNER_IDEMPOTENCY_WINDOW_SECONDS);
        List<WebUiElementCollectTaskEntity> tasks = collectTaskMapper.selectList(new LambdaQueryWrapper<WebUiElementCollectTaskEntity>()
                .eq(WebUiElementCollectTaskEntity::getWorkspaceId, workspaceId)
                .eq(WebUiElementCollectTaskEntity::getRunnerId, runnerId)
                .eq(WebUiElementCollectTaskEntity::getSessionId, sessionId)
                .eq(WebUiElementCollectTaskEntity::getActualUrl, actualUrl)
                .ge(WebUiElementCollectTaskEntity::getCreatedAt, since)
                .orderByDesc(WebUiElementCollectTaskEntity::getId));
        return tasks.stream()
                .filter(task -> !isTerminalStatus(task.getStatus()))
                .findFirst()
                .orElse(null);
    }

    private WebUiElementCollectTaskEntity requireTask(Long taskId, Long workspaceId) {
        WebUiElementCollectTaskEntity entity = collectTaskMapper.selectById(taskId);
        if (entity == null || !workspaceId.equals(entity.getWorkspaceId())) {
            throw new NotFoundException("采集任务不存在");
        }
        return entity;
    }

    private WebUiElementCollectTaskEntity requireTaskForRunner(Long taskId, String runnerId, String sessionId, String currentUrl) {
        if (taskId == null) {
            throw new BadRequestException("采集任务 ID 不能为空");
        }
        WebUiElementCollectTaskEntity entity = collectTaskMapper.selectById(taskId);
        if (entity == null) {
            throw new NotFoundException("采集任务不存在");
        }
        reconcileLocalRunnerTaskBinding(entity, runnerId, sessionId, currentUrl, true);
        return entity;
    }

    private void reconcileLocalRunnerTaskBinding(
            WebUiElementCollectTaskEntity entity,
            String runnerId,
            String sessionId,
            String currentUrl,
            boolean requireRunner
    ) {
        String taskRunnerId = blankToNull(entity.getRunnerId());
        String normalizedRunnerId = blankToNull(runnerId);
        if (taskRunnerId != null && (requireRunner || normalizedRunnerId != null) && !taskRunnerId.equals(normalizedRunnerId)) {
            throw new BadRequestException("Runner 与采集任务不匹配");
        }
        String normalizedCurrentUrl = blankToNull(currentUrl);
        String taskActualUrl = blankToNull(entity.getActualUrl());
        if (normalizedCurrentUrl != null && taskActualUrl != null && !isSameCollectPage(taskActualUrl, normalizedCurrentUrl)) {
            throw new BadRequestException("Runner 当前页面与采集任务页面不一致，请在目标业务页重新采集当前页");
        }
        String taskSessionId = blankToNull(entity.getSessionId());
        String normalizedSessionId = blankToNull(sessionId);
        boolean changed = false;
        if (taskRunnerId == null && normalizedRunnerId != null) {
            entity.setRunnerId(normalizedRunnerId);
            changed = true;
        }
        if (normalizedSessionId != null && !normalizedSessionId.equals(taskSessionId)) {
            entity.setSessionId(normalizedSessionId);
            changed = true;
        }
        if (changed) {
            entity.setUpdatedAt(LocalDateTime.now());
            collectTaskMapper.updateById(entity);
        }
    }

    private boolean isSameCollectPage(String taskUrl, String currentUrl) {
        String normalizedTaskUrl = normalizeCollectPageUrl(taskUrl);
        String normalizedCurrentUrl = normalizeCollectPageUrl(currentUrl);
        return normalizedTaskUrl != null && normalizedTaskUrl.equals(normalizedCurrentUrl);
    }

    private String normalizeCollectPageUrl(String value) {
        String trimmed = blankToNull(value);
        if (trimmed == null) {
            return null;
        }
        try {
            URI uri = URI.create(trimmed);
            String host = blankToNull(uri.getHost());
            if (host != null) {
                String path = blankToNull(uri.getPath());
                String port = uri.getPort() > 0 ? ":" + uri.getPort() : "";
                return stripTrailingSlash(host.toLowerCase(Locale.ROOT) + port + (path == null ? "" : path));
            }
        } catch (IllegalArgumentException ignored) {
            // Fall back to normalized string comparison below.
        }
        String normalized = trimmed.replaceFirst("(?i)^https?://", "");
        int queryIndex = normalized.indexOf('?');
        if (queryIndex >= 0) {
            normalized = normalized.substring(0, queryIndex);
        }
        int hashIndex = normalized.indexOf('#');
        if (hashIndex >= 0) {
            normalized = normalized.substring(0, hashIndex);
        }
        return stripTrailingSlash(normalized.toLowerCase(Locale.ROOT));
    }

    private String stripTrailingSlash(String value) {
        String normalized = value;
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private LocalRunnerCollectValidationCommandResponse prepareLocalRunnerValidationCommand(
            WebUiElementCollectTaskEntity entity,
            LocalRunnerCollectValidationCommandRequest request
    ) {
        List<WebUiElementCollectCandidate> candidates = readCandidates(entity.getCandidatesJson());
        if (isTerminalStatus(entity.getStatus())) {
            return validationCommand(entity, false, "采集任务已结束，无法领取真机验证指令", List.of());
        }
        String status = blankToNull(entity.getStatus());
        if (!"WAITING_LOCAL_VALIDATION".equals(status) && !"VALIDATING".equals(status)) {
            return validationCommand(entity, false, "采集任务尚未进入真机验证阶段", List.of());
        }
        List<WebUiElementCollectValidationTarget> locators = buildRequestedValidationTargets(request, candidates);
        if (locators.isEmpty()) {
            return validationCommand(entity, false, "当前采集任务没有可验证定位器", List.of());
        }
        if ("WAITING_LOCAL_VALIDATION".equals(status)) {
            LocalDateTime now = LocalDateTime.now();
            entity.setStatus("VALIDATING");
            entity.setCollectMessage("本地 Runner 已领取真机验证指令，正在等待验证结果");
            entity.setUpdatedAt(now);
            collectTaskMapper.updateById(entity);
        }
        return validationCommand(entity, true, null, locators);
    }

    private boolean isTerminalStatus(String status) {
        String normalized = blankToNull(status);
        return "COMPLETED".equals(normalized)
                || "FAILED".equals(normalized)
                || "DEGRADED".equals(normalized)
                || "CANCELED".equals(normalized);
    }

    private List<WebUiElementCollectCandidate> readCandidates(String json) {
        String normalized = blankToNull(json);
        if (normalized == null) {
            return List.of();
        }
        try {
            return objectMapper.readValue(normalized, new TypeReference<List<WebUiElementCollectCandidate>>() {
            });
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("采集候选反序列化失败");
        }
    }

    private List<WebUiElementCollectFilterDetail> readFilterDetails(String json) {
        String normalized = blankToNull(json);
        if (normalized == null) {
            return List.of();
        }
        try {
            return objectMapper.readValue(normalized, new TypeReference<List<WebUiElementCollectFilterDetail>>() {
            });
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("采集过滤明细反序列化失败");
        }
    }

    private WebUiElementCollectFilterSummary readFilterSummary(String json, int finalCount) {
        String normalized = blankToNull(json);
        if (normalized == null) {
            return new WebUiElementCollectFilterSummary(finalCount, 0, 0, 0, finalCount);
        }
        try {
            return objectMapper.readValue(normalized, WebUiElementCollectFilterSummary.class);
        } catch (JsonProcessingException exception) {
            throw new BadRequestException("采集过滤摘要反序列化失败");
        }
    }

    private List<WebUiElementCollectFilterLog> buildFilterLogs(
            WebUiElementCollectFilterSummary summary,
            WebUiElementCollectTaskEntity entity
    ) {
        if (summary == null) {
            return List.of();
        }
        List<WebUiElementCollectFilterLog> logs = new ArrayList<>();
        logs.add(filterLog("EMPTY_LOCATOR", summary.emptyLocatorCount(), "空定位候选已过滤"));
        logs.add(filterLog("DUPLICATE_LOCATOR", summary.duplicateCount(), "重复定位器候选已合并"));
        logs.add(filterLog("LOW_STABILITY", summary.lowStabilityCount(), "低稳定性候选已过滤"));
        String collectMessage = entity == null ? null : blankToNull(entity.getCollectMessage());
        int finalCount = entity == null || entity.getFinalCount() == null ? summary.finalCount() : entity.getFinalCount();
        if (collectMessage != null && blankToNull(entity.getAiModelName()) != null) {
            logs.add(new WebUiElementCollectFilterLog(
                    "AI_METADATA",
                    "AI_METADATA_ENHANCE",
                    finalCount,
                    collectMessage
            ));
        }
        logs.add(filterLog("FINAL_CANDIDATE", finalCount, "最终候选"));
        return logs;
    }

    private WebUiElementCollectFilterLog filterLog(String reason, Integer count, String message) {
        return new WebUiElementCollectFilterLog("STATIC_RULE", reason, count == null ? 0 : count, message);
    }

    private WebUiElementCollectFilterDetail filterDetail(
            String reason,
            String message,
            boolean recoverable,
            WebUiElementCollectCandidate candidate,
            int index
    ) {
        return new WebUiElementCollectFilterDetail(
                reason + "-" + index,
                "STATIC_RULE",
                reason,
                message,
                recoverable,
                candidate
        );
    }

    private void ensureTaskDependencies() {
        if (collectTaskMapper == null || workspaceService == null) {
            throw new BadRequestException("采集任务存储尚未初始化");
        }
    }
}
