package com.company.autoplatform.apiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.NotFoundException;
import com.company.autoplatform.settings.EnvConfigEntity;
import com.company.autoplatform.settings.EnvConfigMapper;
import com.company.autoplatform.settings.MockApplicationEntity;
import com.company.autoplatform.settings.MockApplicationMapper;
import com.company.autoplatform.settings.MockBusinessScenarioEntity;
import com.company.autoplatform.settings.MockBusinessScenarioMapper;
import com.company.autoplatform.settings.MockExecutionCredentialService;
import com.company.autoplatform.settings.MockReleaseEntity;
import com.company.autoplatform.settings.MockReleaseMapper;
import com.company.autoplatform.settings.ParamSetEntity;
import com.company.autoplatform.settings.ParamSetMapper;
import com.company.autoplatform.settings.ParamSetVersionEntity;
import com.company.autoplatform.settings.ParamSetVersionMapper;
import com.company.autoplatform.workspace.WorkspaceService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static com.company.autoplatform.apiautomation.ApiAutomationModels.*;
import static com.company.autoplatform.apiautomation.ApiAutomationFormatSupport.*;
import static com.company.autoplatform.apiautomation.ApiExecutionRuntimeModels.*;

/**
 * Environment, Mock and variable-set resolution helpers extracted from {@link ApiExecutionEngineSupport}.
 */
@Component
public class ApiExecutionEnvironmentResolver {

    private static final String API_ENV_TYPE = "API";
    private static final String GLOBAL_VARIABLE_SET_TYPE = "GLOBAL";
    private static final String API_VARIABLE_SET_TYPE = "API_VARIABLE_SET";
    private static final String BUSINESS_VARIABLE_SET_TYPE = "BUSINESS";
    private static final String PAYMENT_CHANNEL_VARIABLE_SET_TYPE = "PAYMENT_CHANNEL";

    private final EnvConfigMapper envConfigMapper;
    private final ParamSetMapper paramSetMapper;
    private final ParamSetVersionMapper paramSetVersionMapper;
    private final MockApplicationMapper mockApplicationMapper;
    private final MockBusinessScenarioMapper mockBusinessScenarioMapper;
    private final MockReleaseMapper mockReleaseMapper;
    private final MockExecutionCredentialService executionCredentialService;
    private final WorkspaceService workspaceService;
    private final String mockPublicBaseUrl;

    public ApiExecutionEnvironmentResolver(
            EnvConfigMapper envConfigMapper,
            ParamSetMapper paramSetMapper,
            ParamSetVersionMapper paramSetVersionMapper,
            MockApplicationMapper mockApplicationMapper,
            MockBusinessScenarioMapper mockBusinessScenarioMapper,
            MockReleaseMapper mockReleaseMapper,
            MockExecutionCredentialService executionCredentialService,
            WorkspaceService workspaceService,
            @Value("${autoplatform.mock.public-base-url:http://localhost:${server.port:8080}/api/mock}") String mockPublicBaseUrl
    ) {
        this.envConfigMapper = envConfigMapper;
        this.paramSetMapper = paramSetMapper;
        this.paramSetVersionMapper = paramSetVersionMapper;
        this.mockApplicationMapper = mockApplicationMapper;
        this.mockBusinessScenarioMapper = mockBusinessScenarioMapper;
        this.mockReleaseMapper = mockReleaseMapper;
        this.executionCredentialService = executionCredentialService;
        this.workspaceService = workspaceService;
        this.mockPublicBaseUrl = mockPublicBaseUrl == null ? "" : trimTrailingSlash(mockPublicBaseUrl);
    }

ResolvedEnvironment resolveEnvironment(Long workspaceId, Long environmentId, String serviceKey) {
    if (environmentId == null) {
        return new ResolvedEnvironment(null, "", List.of(), emptyAuthConfig(), 10000, List.of(), null, null, null, null, null, null, null, null, null, null, null, List.of());
    }
    EnvConfigEntity environment = requireEnvironment(environmentId);
    if (!environment.getWorkspaceId().equals(workspaceId)) {
        throw new BadRequestException("Environment must belong to the same workspace");
    }
    EnvironmentConfigPayload config = ApiAutomationJsonSupport.read(environment.getConfigJson(), EnvironmentConfigPayload.class,
            new EnvironmentConfigPayload(List.of(), emptyAuthConfig(), 10000, List.of(), null, null, null, null, null, List.of()));
    LegacyApiConfigPayload legacyApiConfig = config.apiConfig();
    String configuredBaseUrl = firstNonBlank(environment.getBaseUrl(), legacyApiConfig == null ? null : legacyApiConfig.baseUrl());
    List<EnvironmentServiceEndpoint> services = normalizeServices(config.services(), configuredBaseUrl);
    String defaultServiceKey = normalizeDefaultServiceKey(config.defaultServiceKey(), services);
    String requestedServiceKey = Optional.ofNullable(serviceKey).orElse("").trim();
    String effectiveServiceKey = requestedServiceKey.isEmpty() ? defaultServiceKey : requestedServiceKey;
    if (services.stream().noneMatch(service -> service.key().equals(effectiveServiceKey))) {
        throw new BadRequestException("Selected service does not exist in the environment: " + effectiveServiceKey);
    }
    String baseUrl = services.stream()
            .filter(service -> service.key().equals(effectiveServiceKey))
            .findFirst()
            .map(EnvironmentServiceEndpoint::baseUrl)
            .orElse(environment.getBaseUrl());
    return new ResolvedEnvironment(
            environment.getId(),
            baseUrl,
            firstNonEmpty(config.headers(), legacyApiConfig == null ? null : legacyApiConfig.headers()),
            resolveEnvironmentAuth(config.authConfig(), legacyApiConfig),
            resolveEnvironmentTimeout(config.timeoutMs(), legacyApiConfig),
            defaultList(config.variables()),
            config.defaultVariableSetId(),
            Boolean.FALSE.equals(config.mockEnabled()) ? null : config.mockApplicationId(),
            null,
            null,
            null,
            null,
            null,
            Boolean.FALSE.equals(config.mockEnabled()) ? null : config.mockReleaseId(),
            null,
            null,
            effectiveServiceKey,
            services,
            defaultList(config.variableSetIds()),
            defaultList(config.disabledVariableSetIds())
    );
}

ApiAuthConfigInput resolveEnvironmentAuth(ApiAuthConfigInput authConfig, LegacyApiConfigPayload legacyApiConfig) {
    if (legacyApiConfig == null) {
        return normalizeAuth(authConfig);
    }
    ApiAuthConfigInput legacyAuth = legacyApiConfig.authConfig();
    if (legacyAuth == null) {
        legacyAuth = new ApiAuthConfigInput(
                normalizeLegacyAuthType(legacyApiConfig.authType()),
                new ApiAuthCredentialInput(legacyApiConfig.authBasicUser(), legacyApiConfig.authBasicPass()),
                new ApiAuthCredentialInput(legacyApiConfig.authDigestUser(), legacyApiConfig.authDigestPass()),
                legacyApiConfig.authBearer(),
                legacyApiConfig.authApiKeyName(),
                legacyApiConfig.authApiKeyValue(),
                legacyApiConfig.authApiKeyIn()
        );
    }
    return isEmptyAuth(authConfig) && !isEmptyAuth(legacyAuth)
            ? normalizeAuth(legacyAuth)
            : normalizeAuth(authConfig);
}

String normalizeLegacyAuthType(String authType) {
    if (authType == null || authType.isBlank()) {
        return "NONE";
    }
    String normalized = authType.trim().toUpperCase(Locale.ROOT).replace('-', '_');
    return "APIKEY".equals(normalized) ? "API_KEY" : normalized;
}

Integer resolveEnvironmentTimeout(Integer timeoutMs, LegacyApiConfigPayload legacyApiConfig) {
    if (timeoutMs != null) {
        return timeoutMs;
    }
    return legacyApiConfig == null || legacyApiConfig.timeout() == null ? 10000 : legacyApiConfig.timeout();
}

boolean isEmptyAuth(ApiAuthConfigInput authConfig) {
    if (authConfig == null) {
        return true;
    }
    return (authConfig.authType() == null || authConfig.authType().isBlank() || "NONE".equalsIgnoreCase(authConfig.authType()))
            && blank(authConfig.bearerToken())
            && blank(authConfig.apiKeyName())
            && blank(authConfig.apiKeyValue())
            && emptyCredential(authConfig.basicAuth())
            && emptyCredential(authConfig.digestAuth());
}

boolean emptyCredential(ApiAuthCredentialInput credential) {
    return credential == null || (blank(credential.userName()) && blank(credential.password()));
}

boolean blank(String value) {
    return value == null || value.isBlank();
}

String firstNonBlank(String first, String second) {
    return first != null && !first.isBlank() ? first.trim() : second == null ? "" : second.trim();
}

<T> List<T> firstNonEmpty(List<T> first, List<T> second) {
    return first != null && !first.isEmpty() ? first : defaultList(second);
}

List<ParamSetEntity> loadEnvironmentVariableSets(
        Long workspaceId,
        List<Long> variableSetIds,
        List<Long> disabledVariableSetIds,
        Long defaultVariableSetId
) {
    List<Long> orderedIds = new ArrayList<>(defaultList(variableSetIds));
    if (orderedIds.isEmpty() && defaultVariableSetId != null) {
        orderedIds.add(defaultVariableSetId);
    }
    List<Long> disabledIds = defaultList(disabledVariableSetIds);
    List<ParamSetEntity> result = new ArrayList<>();
    for (Long id : orderedIds) {
        if (id == null || disabledIds.contains(id) || result.stream().anyMatch(item -> id.equals(item.getId()))) {
            continue;
        }
        ParamSetEntity variableSet = requireVariableSet(id);
        ensureVariableSetInWorkspace(variableSet, workspaceId);
        result.add(variableSet);
    }
    return result;
}

ResolvedEnvironment resolveMockEnvironment(Long workspaceId, ResolvedEnvironment environment, Long requestMockApplicationId, Boolean mockEnabled, Long mockBusinessScenarioId, Long mockReleaseId) {
    if (Boolean.FALSE.equals(mockEnabled)) {
        return copyEnvironmentWithMock(environment, null, null, null, null, null, null);
    }
    Long effectiveMockApplicationId = requestMockApplicationId != null ? requestMockApplicationId : environment.mockApplicationId();
    if (effectiveMockApplicationId == null) {
        return copyEnvironmentWithMock(environment, null, null, null, null, null, null);
    }
    MockApplicationEntity application = mockApplicationMapper.selectById(effectiveMockApplicationId);
    if (application == null || !application.getWorkspaceId().equals(workspaceId)) {
        throw new BadRequestException("Mock application must belong to the same workspace");
    }
    if (application.getStatus() != null && application.getStatus() == 0) {
        throw new BadRequestException("Mock application is disabled");
    }
    MockBusinessScenarioEntity businessScenario = resolveMockBusinessScenario(workspaceId, application.getId(), mockBusinessScenarioId);
    Long effectiveMockReleaseId = mockReleaseId != null ? mockReleaseId : environment.mockReleaseId();
    MockReleaseEntity release = resolveMockRelease(application.getId(), workspaceId, effectiveMockReleaseId);
    String baseUrl = mockPublicBaseUrl + "/" + application.getAppCode();
    return copyEnvironmentWithMock(
            environment,
            application.getId(),
            application.getAppName(),
            application.getAppCode(),
            baseUrl,
            businessScenario == null ? null : businessScenario.getId(),
            businessScenario == null ? null : businessScenario.getScenarioName(),
            release == null ? null : release.getId(),
            release == null ? null : release.getVersionNo(),
            executionCredentialService.issue(
                    workspaceService.requireWorkspaceById(workspaceId).getWorkspaceCode(),
                    application.getAppCode(),
                    release == null ? null : release.getId())
    );
}

MockBusinessScenarioEntity resolveMockBusinessScenario(Long workspaceId, Long mockApplicationId, Long mockBusinessScenarioId) {
    if (mockBusinessScenarioId == null) {
        return null;
    }
    MockBusinessScenarioEntity businessScenario = mockBusinessScenarioMapper.selectById(mockBusinessScenarioId);
    if (businessScenario == null
            || !workspaceId.equals(businessScenario.getWorkspaceId())
            || !mockApplicationId.equals(businessScenario.getAppId())) {
        throw new BadRequestException("Mock business scenario must belong to the selected Mock application");
    }
    if (businessScenario.getStatus() != null && businessScenario.getStatus() == 0) {
        throw new BadRequestException("Mock business scenario is disabled");
    }
    return businessScenario;
}

ResolvedEnvironment copyEnvironmentWithMock(ResolvedEnvironment environment, Long mockApplicationId, String mockApplicationName, String mockApplicationCode, String mockBaseUrl, Long mockBusinessScenarioId, String mockBusinessScenarioName) {
    return copyEnvironmentWithMock(environment, mockApplicationId, mockApplicationName, mockApplicationCode, mockBaseUrl,
            mockBusinessScenarioId, mockBusinessScenarioName, null, null, null);
}

ResolvedEnvironment copyEnvironmentWithMock(ResolvedEnvironment environment, Long mockApplicationId, String mockApplicationName, String mockApplicationCode, String mockBaseUrl, Long mockBusinessScenarioId, String mockBusinessScenarioName, Long mockReleaseId, Integer mockReleaseVersion, String mockExecutionToken) {
    return new ResolvedEnvironment(
            environment.environmentId(),
            mockBaseUrl == null ? environment.baseUrl() : mockBaseUrl,
            environment.headers(),
            environment.authConfig(),
            environment.timeoutMs(),
            environment.variables(),
            environment.defaultVariableSetId(),
            mockApplicationId,
            mockApplicationName,
            mockApplicationCode,
            mockBaseUrl,
            mockBusinessScenarioId,
            mockBusinessScenarioName,
            mockReleaseId,
            mockReleaseVersion,
            mockExecutionToken,
            environment.defaultServiceKey(),
            environment.services(),
            environment.variableSetIds(),
            environment.disabledVariableSetIds()
    );
}

List<EnvironmentServiceEndpoint> normalizeServices(List<EnvironmentServiceEndpoint> services, String fallbackBaseUrl) {
    List<EnvironmentServiceEndpoint> normalized = defaultList(services).stream()
            .filter(service -> service != null
                    && service.key() != null && !service.key().isBlank()
                    && service.baseUrl() != null && !service.baseUrl().isBlank())
            .map(service -> new EnvironmentServiceEndpoint(
                    service.key().trim(),
                    service.name() == null || service.name().isBlank() ? service.key().trim() : service.name().trim(),
                    service.baseUrl().trim()
            ))
            .toList();
    if (!normalized.isEmpty()) {
        return normalized;
    }
    return List.of(new EnvironmentServiceEndpoint("default", "默认服务", Optional.ofNullable(fallbackBaseUrl).orElse("").trim()));
}

String normalizeDefaultServiceKey(String defaultServiceKey, List<EnvironmentServiceEndpoint> services) {
    String normalized = Optional.ofNullable(defaultServiceKey).orElse("").trim();
    if (!normalized.isBlank() && services.stream().anyMatch(service -> service.key().equals(normalized))) {
        return normalized;
    }
    return services.isEmpty() ? "default" : services.getFirst().key();
}

void putMockVariables(Map<String, String> variables, ResolvedEnvironment environment) {
    if (environment.mockApplicationId() == null) {
        return;
    }
    variables.put("MOCK_BASE_URL", Optional.ofNullable(environment.mockBaseUrl()).orElse(""));
    variables.put("MOCK_APP_CODE", Optional.ofNullable(environment.mockApplicationCode()).orElse(""));
    variables.put("MOCK_APP_NAME", Optional.ofNullable(environment.mockApplicationName()).orElse(""));
    if (environment.mockBusinessScenarioId() != null) {
        variables.put("MOCK_BUSINESS_SCENARIO_ID", String.valueOf(environment.mockBusinessScenarioId()));
        variables.put("MOCK_BUSINESS_SCENARIO_NAME", Optional.ofNullable(environment.mockBusinessScenarioName()).orElse(""));
    }
}

void putServiceVariables(Map<String, String> variables, ResolvedEnvironment environment) {
    variables.put("BASE_URL", Optional.ofNullable(environment.baseUrl()).orElse(""));
    variables.put("DEFAULT_SERVICE_URL", Optional.ofNullable(environment.baseUrl()).orElse(""));
    variables.put("DEFAULT_SERVICE_KEY", Optional.ofNullable(environment.defaultServiceKey()).orElse(""));
    for (EnvironmentServiceEndpoint service : defaultList(environment.services())) {
        variables.put(service.key(), Optional.ofNullable(service.baseUrl()).orElse(""));
    }
}

Integer resolveLatestVariableSetVersionNo(Long variableSetId) {
    if (variableSetId == null) {
        return null;
    }
    return paramSetVersionMapper.selectList(new LambdaQueryWrapper<ParamSetVersionEntity>()
                    .eq(ParamSetVersionEntity::getParamSetId, variableSetId)
                    .eq(ParamSetVersionEntity::getLatest, true)
                    .last("LIMIT 1"))
            .stream()
            .findFirst()
            .map(ParamSetVersionEntity::getVersionNo)
            .orElse(null);
}

String rebuildContextSnapshot(String snapshotJson, ResolvedEnvironment environment, Map<String, String> variables) {
    RuntimeContextSnapshot snapshot = ApiAutomationJsonSupport.read(snapshotJson, RuntimeContextSnapshot.class,
            new RuntimeContextSnapshot(null, null, List.of(), null, Map.of()));
    return buildContextSnapshot(environment, snapshot.variableSet(), defaultList(snapshot.variableSets()), variables);
}

String buildContextSnapshot(ResolvedEnvironment environment, ParamSetEntity effectiveVariableSet, List<RuntimeVariableSetSnapshot> variableSets, Map<String, String> variables) {
    RuntimeVariableSetSnapshot effectiveSnapshot = effectiveVariableSet == null
            ? null
            : new RuntimeVariableSetSnapshot(effectiveVariableSet.getId(), effectiveVariableSet.getParamName(), resolveLatestVariableSetVersionNo(effectiveVariableSet.getId()));
    return buildContextSnapshot(environment, effectiveSnapshot, variableSets, variables);
}

String buildContextSnapshot(ResolvedEnvironment environment, RuntimeVariableSetSnapshot effectiveVariableSet, List<RuntimeVariableSetSnapshot> variableSets, Map<String, String> variables) {
    return ApiAutomationJsonSupport.toJson(new RuntimeContextSnapshot(
            environment.environmentId() == null ? null : new RuntimeEnvironmentSnapshot(
                    environment.environmentId(),
                    environment.baseUrl(),
                    environment.timeoutMs(),
                    environment.defaultServiceKey(),
                    defaultList(environment.services())
            ),
            effectiveVariableSet,
            defaultList(variableSets),
            environment.mockApplicationId() == null ? null : new RuntimeMockSnapshot(
                    environment.mockApplicationId(),
                    environment.mockApplicationName(),
                    environment.mockApplicationCode(),
                    environment.mockBaseUrl(),
                    environment.mockBusinessScenarioId(),
                    environment.mockBusinessScenarioName(),
                    environment.mockReleaseId(),
                    environment.mockReleaseVersion()
            ),
            maskRuntimeVariables(variables)
    ), "Failed to serialize API execution context snapshot");
}

MockReleaseEntity activeMockRelease(Long mockApplicationId, Long workspaceId) {
    if (mockApplicationId == null) {
        return null;
    }
    LambdaQueryWrapper<MockReleaseEntity> query = new LambdaQueryWrapper<MockReleaseEntity>()
            .eq(MockReleaseEntity::getAppId, mockApplicationId)
            .eq(MockReleaseEntity::getActive, 1);
    if (workspaceId != null) {
        query.eq(MockReleaseEntity::getWorkspaceId, workspaceId);
    }
    return mockReleaseMapper.selectOne(query.orderByDesc(MockReleaseEntity::getVersionNo).last("LIMIT 1"));
}

MockReleaseEntity resolveMockRelease(Long mockApplicationId, Long workspaceId, Long requestedReleaseId) {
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

List<ParamSetEntity> listGlobalVariableSets(Long workspaceId) {
    if (workspaceId == null) {
        return List.of();
    }
    return paramSetMapper.selectList(new LambdaQueryWrapper<ParamSetEntity>()
            .eq(ParamSetEntity::getWorkspaceId, workspaceId)
            .eq(ParamSetEntity::getParamType, GLOBAL_VARIABLE_SET_TYPE)
            .eq(ParamSetEntity::getStatus, 1)
            .orderByAsc(ParamSetEntity::getId));
}

void applyVariableSets(Map<String, String> variables, List<ParamSetEntity> variableSets, List<RuntimeVariableSetSnapshot> snapshots) {
    for (ParamSetEntity variableSet : defaultList(variableSets)) {
        applyVariableSet(variables, variableSet, snapshots);
    }
}

void applyVariableSet(Map<String, String> variables, ParamSetEntity variableSet, List<RuntimeVariableSetSnapshot> snapshots) {
    if (variableSet == null || variableSet.getStatus() != null && variableSet.getStatus() == 0) {
        return;
    }
    for (ApiVariableItem variable : readVariables(variableSet.getContentJson())) {
        if (variable.name() != null) {
            variables.put(variable.name(), variable.value() == null ? "" : variable.value());
        }
    }
    snapshots.add(new RuntimeVariableSetSnapshot(variableSet.getId(), variableSet.getParamName(), resolveLatestVariableSetVersionNo(variableSet.getId())));
}

Map<String, String> maskRuntimeVariables(Map<String, String> variables) {
    LinkedHashMap<String, String> masked = new LinkedHashMap<>();
    if (variables == null) {
        return masked;
    }
    variables.forEach((key, value) -> masked.put(key, isSensitiveVariableName(key) ? "******" : Optional.ofNullable(value).orElse("")));
    return masked;
}

boolean isSensitiveVariableName(String key) {
    if (key == null) {
        return false;
    }
    String normalized = key.toLowerCase(Locale.ROOT);
    return normalized.contains("password")
            || normalized.contains("passwd")
            || normalized.contains("secret")
            || normalized.contains("token")
            || normalized.contains("accesskey")
            || normalized.contains("privatekey");
}

String trimTrailingSlash(String value) {
    String normalized = Optional.ofNullable(value).filter(item -> !item.isBlank()).orElse("http://localhost:8080/api/mock").trim();
    while (normalized.endsWith("/")) {
        normalized = normalized.substring(0, normalized.length() - 1);
    }
    return normalized;
}

EnvConfigEntity requireEnvironment(Long id) {
    EnvConfigEntity entity = envConfigMapper.selectById(id);
    if (entity == null || !ApiEnvironmentTypeSupport.isApiUsable(entity.getEnvType())) {
        throw new NotFoundException("API environment not found");
    }
    return entity;
}

ParamSetEntity requireVariableSet(Long id) {
    ParamSetEntity entity = paramSetMapper.selectById(id);
    if (entity == null || !isApiRuntimeVariableSet(entity.getParamType())) {
        throw new NotFoundException("API variable set not found");
    }
    return entity;
}

boolean isApiRuntimeVariableSet(String paramType) {
    return API_VARIABLE_SET_TYPE.equals(paramType)
            || BUSINESS_VARIABLE_SET_TYPE.equals(paramType)
            || PAYMENT_CHANNEL_VARIABLE_SET_TYPE.equals(paramType);
}

void ensureVariableSetInWorkspace(ParamSetEntity variableSet, Long workspaceId) {
    if (!variableSet.getWorkspaceId().equals(workspaceId)) {
        throw new BadRequestException("Variable set must belong to the same workspace");
    }
}
}
