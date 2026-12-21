package com.company.autoplatform.webuiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.NotFoundException;
import com.company.autoplatform.settings.MockApplicationEntity;
import com.company.autoplatform.settings.MockApplicationMapper;
import com.company.autoplatform.settings.MockExecutionCredentialService;
import com.company.autoplatform.settings.MockReleaseEntity;
import com.company.autoplatform.settings.MockReleaseMapper;
import com.company.autoplatform.settings.ParamSetEntity;
import com.company.autoplatform.settings.ParamSetMapper;
import com.company.autoplatform.workspace.WorkspaceService;
import com.company.autoplatform.webuiautomation.WebUiEnvironmentResolver.EnvironmentResolution;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.defaultList;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeBrowserType;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeCaseTimeout;

/**
 * Resolves the effective run profile (environment, variable sets, mock application) for a Web UI case run.
 */
@Component
public class WebUiExecutionProfileResolver {

    private static final String GLOBAL_VARIABLE_SET_TYPE = "GLOBAL";
    private static final String BUSINESS_VARIABLE_SET_TYPE = "BUSINESS";
    private static final String PAYMENT_CHANNEL_VARIABLE_SET_TYPE = "PAYMENT_CHANNEL";

    private final ParamSetMapper paramSetMapper;
    private final MockApplicationMapper mockApplicationMapper;
    private final MockReleaseMapper mockReleaseMapper;
    private final MockExecutionCredentialService executionCredentialService;
    private final WorkspaceService workspaceService;
    private final WebUiExecutionContextSupport executionContextSupport;
    private final String mockPublicBaseUrl;

    public WebUiExecutionProfileResolver(
            ParamSetMapper paramSetMapper,
            MockApplicationMapper mockApplicationMapper,
            MockReleaseMapper mockReleaseMapper,
            MockExecutionCredentialService executionCredentialService,
            WorkspaceService workspaceService,
            WebUiExecutionContextSupport executionContextSupport,
            @Value("${autoplatform.mock.public-base-url:http://localhost:${server.port:8080}/api/mock}") String mockPublicBaseUrl
    ) {
        this.paramSetMapper = paramSetMapper;
        this.mockApplicationMapper = mockApplicationMapper;
        this.mockReleaseMapper = mockReleaseMapper;
        this.executionCredentialService = executionCredentialService;
        this.workspaceService = workspaceService;
        this.executionContextSupport = executionContextSupport;
        this.mockPublicBaseUrl = trimTrailingSlash(mockPublicBaseUrl);
    }

    public RunProfile resolveRunProfile(
            WebUiCaseEntity webCase,
            EnvironmentResolution environment,
            Boolean requestHeadless,
            Long requestVariableSetId,
            Long requestMockApplicationId,
            Boolean mockEnabled,
            Map<String, String> runtimeVariables
    ) {
        return resolveRunProfile(webCase, environment, requestHeadless, requestVariableSetId,
                requestMockApplicationId, null, mockEnabled, runtimeVariables);
    }

    public RunProfile resolveRunProfile(
            WebUiCaseEntity webCase,
            EnvironmentResolution environment,
            Boolean requestHeadless,
            Long requestVariableSetId,
            Long requestMockApplicationId,
            Long requestMockReleaseId,
            Boolean mockEnabled,
            Map<String, String> runtimeVariables
    ) {
        String browserType = environment == null ? webCase.getBrowserType() : environment.browserType();
        Boolean headless = requestHeadless != null ? requestHeadless : (environment == null ? webCase.getHeadless() : environment.headless());
        String baseUrl = environment == null ? webCase.getBaseUrl() : environment.baseUrl();
        Integer timeoutMs = environment == null ? webCase.getDefaultTimeoutMs() : environment.defaultTimeoutMs();
        List<VariableSetResolution> environmentVariableSets = resolveVariableSets(
                environment == null ? List.of() : environment.variableSetIds(),
                environment == null ? List.of() : environment.disabledVariableSetIds(),
                environment == null ? null : environment.defaultVariableSetId(),
                webCase.getWorkspaceId()
        );
        VariableSetResolution defaultVariableSet = environmentVariableSets.stream()
                .filter(item -> environment != null && environment.defaultVariableSetId() != null
                        && environment.defaultVariableSetId().equals(item.id()))
                .findFirst()
                .orElse(null);
        VariableSetResolution runtimeVariableSet = requestVariableSetId == null
                || defaultVariableSet != null && requestVariableSetId.equals(defaultVariableSet.id())
                ? null
                : resolveVariableSet(requestVariableSetId, webCase.getWorkspaceId());
        VariableSetResolution effectiveVariableSet = runtimeVariableSet == null ? defaultVariableSet : runtimeVariableSet;
        MockResolution mock = resolveMockApplication(
                Boolean.FALSE.equals(mockEnabled) ? null : (requestMockApplicationId == null && environment != null ? environment.mockApplicationId() : requestMockApplicationId),
                Boolean.FALSE.equals(mockEnabled) ? null : (requestMockReleaseId == null && environment != null ? environment.mockReleaseId() : requestMockReleaseId),
                webCase.getWorkspaceId()
        );
        if (mock != null) {
            baseUrl = mock.baseUrl();
        }
        List<WebUiExecutionContextSupport.VariableSetSnapshot> variableSetSnapshots = new ArrayList<>();
        Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables = executionContextSupport.mergeVariables(
                executionContextSupport.builtInVariables(),
                List.of(),
                List.of(),
                null
        );
        applyVariableSets(variables, listGlobalVariableSets(webCase.getWorkspaceId()), variableSetSnapshots);
        for (int index = environmentVariableSets.size() - 1; index >= 0; index--) {
            applyVariableSet(variables, environmentVariableSets.get(index), variableSetSnapshots);
        }
        putServiceRuntimeVariables(variables, environment);
        putMockRuntimeVariables(variables, mock);
        executionContextSupport.putVariableItems(variables, environment == null ? List.of() : environment.variables());
        applyVariableSet(variables, runtimeVariableSet, variableSetSnapshots);
        putRuntimeVariables(variables, runtimeVariables);
        String normalizedBrowserType = normalizeBrowserType(browserType);
        boolean normalizedHeadless = headless == null || headless;
        String resolvedBaseUrl = executionContextSupport.replaceVariables(blankToNull(baseUrl), variables);
        int normalizedTimeoutMs = normalizeCaseTimeout(timeoutMs);
        return new RunProfile(
                environment == null ? null : environment.bridgeId(),
                environment == null ? null : environment.name(),
                normalizedBrowserType,
                normalizedHeadless,
                resolvedBaseUrl,
                normalizedTimeoutMs,
                effectiveVariableSet == null ? null : effectiveVariableSet.id(),
                effectiveVariableSet == null ? null : effectiveVariableSet.name(),
                variables,
                mock == null ? null : mock.executionToken(executionCredentialService),
                executionContextSupport.toJson(new WebUiExecutionContextSupport.ExecutionContextSnapshot(
                        environment == null ? null : new WebUiExecutionContextSupport.EnvironmentSnapshot(
                                environment.bridgeId(),
                                environment.name(),
                                resolvedBaseUrl,
                                normalizedBrowserType,
                                normalizedHeadless,
                                normalizedTimeoutMs,
                                environment.defaultServiceKey(),
                                environment.services()
                        ),
                        effectiveVariableSet == null ? null : effectiveVariableSet.id(),
                        effectiveVariableSet == null ? null : effectiveVariableSet.name(),
                        variableSetSnapshots,
                        mock == null ? null : new WebUiExecutionContextSupport.MockSnapshot(
                        mock.id(),
                        mock.appName(),
                        mock.appCode(),
                        mock.baseUrl(),
                                mock.releaseId(),
                                mock.releaseVersion()
                        ),
                        executionContextSupport.maskVariables(variables),
                        null,
                        null
                ), "Failed to serialize Web UI execution context snapshot")
        );
    }

    private MockResolution resolveMockApplication(Long mockApplicationId, Long mockReleaseId, Long workspaceId) {
        if (mockApplicationId == null) {
            return null;
        }
        MockApplicationEntity application = mockApplicationMapper.selectById(mockApplicationId);
        if (application == null || !workspaceId.equals(application.getWorkspaceId())) {
            throw new BadRequestException("Mock application must belong to the same workspace");
        }
        if (application.getStatus() != null && application.getStatus() == 0) {
            throw new BadRequestException("Mock application is disabled");
        }
        return new MockResolution(
                application.getId(),
                application.getAppName(),
                application.getAppCode(),
                mockPublicBaseUrl + "/" + application.getAppCode(),
                resolveMockRelease(application.getId(), workspaceId, mockReleaseId),
                workspaceService.requireWorkspaceById(workspaceId).getWorkspaceCode()
        );
    }

    private MockReleaseEntity activeMockRelease(Long mockApplicationId, Long workspaceId) {
        if (mockApplicationId == null) {
            return null;
        }
        return mockReleaseMapper.selectOne(new LambdaQueryWrapper<MockReleaseEntity>()
                .eq(MockReleaseEntity::getAppId, mockApplicationId)
                .eq(workspaceId != null, MockReleaseEntity::getWorkspaceId, workspaceId)
                .eq(MockReleaseEntity::getActive, 1)
                .orderByDesc(MockReleaseEntity::getVersionNo)
                .last("LIMIT 1"));
    }

    private MockReleaseEntity resolveMockRelease(Long mockApplicationId, Long workspaceId, Long requestedReleaseId) {
        if (requestedReleaseId == null) {
            return activeMockRelease(mockApplicationId, workspaceId);
        }
        MockReleaseEntity release = mockReleaseMapper.selectOne(new LambdaQueryWrapper<MockReleaseEntity>()
                .eq(MockReleaseEntity::getId, requestedReleaseId)
                .eq(MockReleaseEntity::getAppId, mockApplicationId)
                .eq(workspaceId != null, MockReleaseEntity::getWorkspaceId, workspaceId));
        if (release == null) {
            throw new BadRequestException("Mock release must belong to the selected Mock application and workspace");
        }
        return release;
    }

    private void putServiceRuntimeVariables(Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables, EnvironmentResolution environment) {
        if (variables == null || environment == null) {
            return;
        }
        variables.put("BASE_URL", new WebUiExecutionContextSupport.RuntimeVariable(environment.baseUrl() == null ? "" : environment.baseUrl(), false));
        variables.put("DEFAULT_SERVICE_URL", new WebUiExecutionContextSupport.RuntimeVariable(environment.baseUrl() == null ? "" : environment.baseUrl(), false));
        variables.put("DEFAULT_SERVICE_KEY", new WebUiExecutionContextSupport.RuntimeVariable(environment.defaultServiceKey() == null ? "" : environment.defaultServiceKey(), false));
        for (WebUiExecutionContextSupport.ServiceEndpoint service : defaultList(environment.services())) {
            variables.put(service.key(), new WebUiExecutionContextSupport.RuntimeVariable(service.baseUrl() == null ? "" : service.baseUrl(), false));
        }
    }

    private void putMockRuntimeVariables(Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables, MockResolution mock) {
        if (variables == null || mock == null) {
            return;
        }
        variables.put("MOCK_BASE_URL", new WebUiExecutionContextSupport.RuntimeVariable(mock.baseUrl(), false));
        variables.put("MOCK_APP_CODE", new WebUiExecutionContextSupport.RuntimeVariable(mock.appCode(), false));
        variables.put("MOCK_APP_NAME", new WebUiExecutionContextSupport.RuntimeVariable(mock.appName(), false));
    }

    private void putRuntimeVariables(Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables, Map<String, String> runtimeVariables) {
        if (variables == null || runtimeVariables == null) {
            return;
        }
        runtimeVariables.forEach((name, value) -> {
            if (name != null && !name.isBlank()) {
                variables.put(name.trim(), new WebUiExecutionContextSupport.RuntimeVariable(value == null ? "" : value, false));
            }
        });
    }

    private List<ParamSetEntity> listGlobalVariableSets(Long workspaceId) {
        if (workspaceId == null) {
            return List.of();
        }
        return paramSetMapper.selectList(new LambdaQueryWrapper<ParamSetEntity>()
                .eq(ParamSetEntity::getWorkspaceId, workspaceId)
                .eq(ParamSetEntity::getParamType, GLOBAL_VARIABLE_SET_TYPE)
                .eq(ParamSetEntity::getStatus, 1)
                .orderByAsc(ParamSetEntity::getId));
    }

    private void applyVariableSets(
            Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables,
            List<ParamSetEntity> variableSets,
            List<WebUiExecutionContextSupport.VariableSetSnapshot> snapshots
    ) {
        for (ParamSetEntity variableSet : defaultList(variableSets)) {
            applyVariableSet(
                    variables,
                    new VariableSetResolution(variableSet.getId(), variableSet.getParamName(), executionContextSupport.readVariables(variableSet.getContentJson())),
                    snapshots
            );
        }
    }

    private void applyVariableSet(
            Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables,
            VariableSetResolution variableSet,
            List<WebUiExecutionContextSupport.VariableSetSnapshot> snapshots
    ) {
        if (variableSet == null) {
            return;
        }
        executionContextSupport.putVariableItems(variables, variableSet.variables());
        snapshots.add(new WebUiExecutionContextSupport.VariableSetSnapshot(variableSet.id(), variableSet.name()));
    }

    private VariableSetResolution resolveVariableSet(Long variableSetId, Long workspaceId) {
        if (variableSetId == null) {
            return null;
        }
        ParamSetEntity variableSet = paramSetMapper.selectById(variableSetId);
        if (variableSet == null || !isWebUiRuntimeVariableSet(variableSet.getParamType())) {
            throw new NotFoundException("Web UI variable set not found");
        }
        if (!workspaceId.equals(variableSet.getWorkspaceId())) {
            throw new BadRequestException("Web UI variable set must belong to the same workspace");
        }
        if (variableSet.getStatus() != null && variableSet.getStatus() == 0) {
            throw new BadRequestException("Web UI variable set is disabled");
        }
        return new VariableSetResolution(
                variableSet.getId(),
                variableSet.getParamName(),
                executionContextSupport.readVariables(variableSet.getContentJson())
        );
    }

    private List<VariableSetResolution> resolveVariableSets(
            List<Long> variableSetIds,
            List<Long> disabledVariableSetIds,
            Long defaultVariableSetId,
            Long workspaceId
    ) {
        List<Long> orderedIds = new ArrayList<>(defaultList(variableSetIds));
        if (orderedIds.isEmpty() && defaultVariableSetId != null) {
            orderedIds.add(defaultVariableSetId);
        }
        List<Long> disabledIds = defaultList(disabledVariableSetIds);
        List<VariableSetResolution> result = new ArrayList<>();
        for (Long id : orderedIds) {
            if (id == null || disabledIds.contains(id) || result.stream().anyMatch(item -> id.equals(item.id()))) {
                continue;
            }
            result.add(resolveVariableSet(id, workspaceId));
        }
        return result;
    }

    private boolean isWebUiRuntimeVariableSet(String paramType) {
        return WebUiExecutionContextSupport.WEB_UI_VARIABLE_SET_TYPE.equals(paramType)
                || BUSINESS_VARIABLE_SET_TYPE.equals(paramType)
                || PAYMENT_CHANNEL_VARIABLE_SET_TYPE.equals(paramType);
    }

    private String trimTrailingSlash(String value) {
        String normalized = value == null || value.isBlank() ? "http://localhost:8080/api/mock" : value.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
