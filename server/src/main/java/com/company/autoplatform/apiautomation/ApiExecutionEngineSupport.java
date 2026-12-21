package com.company.autoplatform.apiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.NotFoundException;
import com.company.autoplatform.execution.ReportEntity;
import com.company.autoplatform.execution.ReportMapper;
import com.company.autoplatform.execution.TaskEntity;
import com.company.autoplatform.execution.TaskMapper;
import com.company.autoplatform.settings.EnvConfigEntity;
import com.company.autoplatform.settings.EnvConfigMapper;
import com.company.autoplatform.settings.MockApplicationEntity;
import com.company.autoplatform.settings.MockApplicationMapper;
import com.company.autoplatform.settings.MockBusinessScenarioEntity;
import com.company.autoplatform.settings.MockBusinessScenarioMapper;
import com.company.autoplatform.settings.MockReleaseEntity;
import com.company.autoplatform.settings.MockReleaseMapper;
import com.company.autoplatform.settings.MockExecutionCredentialService;
import com.company.autoplatform.settings.ParamSetEntity;
import com.company.autoplatform.settings.ParamSetMapper;
import com.company.autoplatform.settings.ParamSetVersionEntity;
import com.company.autoplatform.settings.ParamSetVersionMapper;
import com.company.autoplatform.workspace.WorkspaceService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.company.autoplatform.apiautomation.ApiAutomationModels.*;
import static com.company.autoplatform.apiautomation.ApiAutomationFormatSupport.*;
import static com.company.autoplatform.apiautomation.ApiExecutionRuntimeModels.*;

@Service
public class ApiExecutionEngineSupport {

    private static final String API_ENV_TYPE = "API";
    private static final String RESULT_PASSED = "PASSED";
    private static final String RESULT_NOT_PASSED = "NOT_PASSED";
    private static final String RESULT_NO_ASSERTION = "NO_ASSERTION";
    private static final String RESULT_FAILED = "FAILED";
    private static final String GLOBAL_VARIABLE_SET_TYPE = "GLOBAL";
    private static final String API_VARIABLE_SET_TYPE = "API_VARIABLE_SET";
    private static final String BUSINESS_VARIABLE_SET_TYPE = "BUSINESS";
    private static final String PAYMENT_CHANNEL_VARIABLE_SET_TYPE = "PAYMENT_CHANNEL";
    private static final String SCENARIO_RESOURCE_TYPE_DEFINITION = "DEFINITION";
    private static final String SCENARIO_RESOURCE_TYPE_CASE = "CASE";
    private static final String SCENARIO_STEP_API = "API";
    private static final String SCENARIO_STEP_API_CASE = "API_CASE";
    private static final String SCENARIO_STEP_CUSTOM_REQUEST = "CUSTOM_REQUEST";
    private static final String SCENARIO_STEP_API_SCENARIO = "API_SCENARIO";
    private static final String SCENARIO_STEP_REF_COPY = "COPY";
    private static final String SCENARIO_STEP_REF_REF = "REF";
    private static final String SCENARIO_STEP_REF_DIRECT = "DIRECT";
    private static final String SCENARIO_STEP_IF_CONTROLLER = "IF_CONTROLLER";
    private static final String SCENARIO_STEP_LOOP_CONTROLLER = "LOOP_CONTROLLER";
    private static final String SCENARIO_STEP_ONCE_ONLY_CONTROLLER = "ONCE_ONLY_CONTROLLER";
    private static final String SCENARIO_STEP_CONSTANT_TIMER = "CONSTANT_TIMER";
    private static final String SCENARIO_STEP_SCRIPT = "SCRIPT";
    private static final Set<String> SUCCESS_RESULTS = Set.of("SUCCESS", "FAILED");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final ApiDefinitionMapper definitionMapper;
    private final ApiDefinitionCaseMapper caseMapper;
    private final ApiScenarioMapper scenarioMapper;
    private final EnvConfigMapper envConfigMapper;
    private final ParamSetMapper paramSetMapper;
    private final ParamSetVersionMapper paramSetVersionMapper;
    private final MockApplicationMapper mockApplicationMapper;
    private final MockBusinessScenarioMapper mockBusinessScenarioMapper;
    private final MockReleaseMapper mockReleaseMapper;
    private final MockExecutionCredentialService executionCredentialService;
    private final TaskMapper taskMapper;
    private final ReportMapper reportMapper;
    private final ApiWorkspaceScopeSupport workspaceScopeSupport;
    private final WorkspaceService workspaceService;
    private final ApiAssertionEvaluator assertionEvaluator;
    private final ApiAssertionSupport assertionSupport;
    private final ApiRequestExecutionSupport requestExecutionSupport;
    private final ApiProcessorExecutor processorExecutor;
    private final ApiScenarioExecutionSupport scenarioExecutionSupport;
    private final ApiRunResultPersistenceSupport runResultPersistenceSupport;
    private final ApiRunFinalizerSupport runFinalizerSupport;
    private final ApiVariableResolver variableResolver;
    private final ApiExecutionEnvironmentResolver envResolver;

    public ApiExecutionEngineSupport(
            ApiDefinitionMapper definitionMapper,
            ApiDefinitionCaseMapper caseMapper,
            ApiScenarioMapper scenarioMapper,
            EnvConfigMapper envConfigMapper,
            ParamSetMapper paramSetMapper,
            ParamSetVersionMapper paramSetVersionMapper,
            MockApplicationMapper mockApplicationMapper,
            MockBusinessScenarioMapper mockBusinessScenarioMapper,
            MockReleaseMapper mockReleaseMapper,
            MockExecutionCredentialService executionCredentialService,
            TaskMapper taskMapper,
            ReportMapper reportMapper,
            ApiWorkspaceScopeSupport workspaceScopeSupport,
            ApiAssertionEvaluator assertionEvaluator,
            ApiAssertionSupport assertionSupport,
            ApiRequestExecutionSupport requestExecutionSupport,
            ApiProcessorExecutor processorExecutor,
            ApiScenarioExecutionSupport scenarioExecutionSupport,
            ApiRunResultPersistenceSupport runResultPersistenceSupport,
            ApiRunFinalizerSupport runFinalizerSupport,
            ApiVariableResolver variableResolver,
            WorkspaceService workspaceService,
            ApiExecutionEnvironmentResolver envResolver
    ) {
        this.definitionMapper = definitionMapper;
        this.caseMapper = caseMapper;
        this.scenarioMapper = scenarioMapper;
        this.envConfigMapper = envConfigMapper;
        this.paramSetMapper = paramSetMapper;
        this.paramSetVersionMapper = paramSetVersionMapper;
        this.mockApplicationMapper = mockApplicationMapper;
        this.mockBusinessScenarioMapper = mockBusinessScenarioMapper;
        this.mockReleaseMapper = mockReleaseMapper;
        this.executionCredentialService = executionCredentialService;
        this.taskMapper = taskMapper;
        this.reportMapper = reportMapper;
        this.workspaceScopeSupport = workspaceScopeSupport;
        this.assertionEvaluator = assertionEvaluator;
        this.assertionSupport = assertionSupport;
        this.requestExecutionSupport = requestExecutionSupport;
        this.processorExecutor = processorExecutor;
        this.scenarioExecutionSupport = scenarioExecutionSupport;
        this.runResultPersistenceSupport = runResultPersistenceSupport;
        this.runFinalizerSupport = runFinalizerSupport;
        this.variableResolver = variableResolver;
        this.workspaceService = workspaceService;
        this.envResolver = envResolver;
    }
    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, (Long) null, null, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Long mockApplicationId, Boolean mockEnabled) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, mockApplicationId, mockEnabled, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Long mockApplicationId, Boolean mockEnabled, Long mockBusinessScenarioId) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, mockApplicationId, mockEnabled, mockBusinessScenarioId, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Long mockApplicationId, Boolean mockEnabled, Long mockBusinessScenarioId, Long mockReleaseId) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, mockApplicationId, mockEnabled, mockBusinessScenarioId, mockReleaseId, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Long mockApplicationId, Boolean mockEnabled, Long mockBusinessScenarioId, Long mockReleaseId, String serviceKey) {
        ResolvedEnvironment environment = envResolver.resolveEnvironment(workspaceId, environmentId, serviceKey);
        environment = envResolver.resolveMockEnvironment(workspaceId, environment, mockApplicationId, mockEnabled, mockBusinessScenarioId, mockReleaseId);
        Map<String, String> variables = new LinkedHashMap<>();
        List<RuntimeVariableSetSnapshot> variableSetSnapshots = new ArrayList<>();
        envResolver.applyVariableSets(variables, envResolver.listGlobalVariableSets(workspaceId), variableSetSnapshots);
        List<ParamSetEntity> environmentVariableSets = envResolver.loadEnvironmentVariableSets(
                workspaceId,
                environment.variableSetIds(),
                environment.disabledVariableSetIds(),
                environment.defaultVariableSetId()
        );
        for (int index = environmentVariableSets.size() - 1; index >= 0; index--) {
            envResolver.applyVariableSet(variables, environmentVariableSets.get(index), variableSetSnapshots);
        }
        for (ApiVariableItem variable : defaultList(environment.variables())) {
            if (variable != null && variable.name() != null && !variable.name().isBlank()) {
                variables.put(variable.name(), variable.value() == null ? "" : variable.value());
            }
        }
        envResolver.putServiceVariables(variables, environment);
        envResolver.putMockVariables(variables, environment);
        ParamSetEntity defaultVariableSet = null;
        if (environment.defaultVariableSetId() != null) {
            for (ParamSetEntity variableSet : environmentVariableSets) {
                if (environment.defaultVariableSetId().equals(variableSet.getId())) {
                    defaultVariableSet = variableSet;
                    break;
                }
            }
        }
        ParamSetEntity runtimeVariableSet = null;
        if (variableSetId != null && (defaultVariableSet == null || !variableSetId.equals(defaultVariableSet.getId()))) {
            runtimeVariableSet = envResolver.requireVariableSet(variableSetId);
            envResolver.ensureVariableSetInWorkspace(runtimeVariableSet, workspaceId);
            envResolver.applyVariableSet(variables, runtimeVariableSet, variableSetSnapshots);
        }
        ParamSetEntity effectiveVariableSet = runtimeVariableSet != null ? runtimeVariableSet : defaultVariableSet;
        variables = variableResolver.resolveVariableValues(variables);
        return new ExecutionContext(environment, variables, envResolver.buildContextSnapshot(environment, effectiveVariableSet, variableSetSnapshots, variables));
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Map<String, String> rowVariables) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, rowVariables, null, null, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Map<String, String> rowVariables, Long mockApplicationId, Boolean mockEnabled) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, rowVariables, mockApplicationId, mockEnabled, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Map<String, String> rowVariables, Long mockApplicationId, Boolean mockEnabled, Long mockBusinessScenarioId) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, rowVariables, mockApplicationId, mockEnabled, mockBusinessScenarioId, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Map<String, String> rowVariables, Long mockApplicationId, Boolean mockEnabled, Long mockBusinessScenarioId, Long mockReleaseId) {
        return buildExecutionContext(workspaceId, environmentId, variableSetId, rowVariables, mockApplicationId, mockEnabled, mockBusinessScenarioId, mockReleaseId, null);
    }

    ExecutionContext buildExecutionContext(Long workspaceId, Long environmentId, Long variableSetId, Map<String, String> rowVariables, Long mockApplicationId, Boolean mockEnabled, Long mockBusinessScenarioId, Long mockReleaseId, String serviceKey) {
        ExecutionContext context = buildExecutionContext(workspaceId, environmentId, variableSetId, mockApplicationId, mockEnabled, mockBusinessScenarioId, mockReleaseId, serviceKey);
        if (rowVariables != null) {
            rowVariables.forEach((key, value) -> {
                if (key != null && !key.isBlank()) {
                    context.variables().put(key.trim(), value == null ? "" : value);
                }
            });
        }
        Map<String, String> variables = variableResolver.resolveVariableValues(context.variables());
        return new ExecutionContext(context.environment(), variables, envResolver.rebuildContextSnapshot(context.contextSnapshotJson(), context.environment(), variables));
    }

    RunEnvelope createRunEnvelope(Long workspaceId, String engineType, String prefix, String targetName) {
        LocalDateTime now = LocalDateTime.now();
        TaskEntity task = new TaskEntity();
        task.setWorkspaceId(workspaceId);
        task.setTaskName(prefix + " - " + targetName);
        task.setEngineType(engineType);
        task.setTaskStatus("RUNNING");
        task.setSummary(targetName);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        taskMapper.insert(task);

        ReportEntity report = new ReportEntity();
        report.setWorkspaceId(workspaceId);
        report.setTaskId(task.getId());
        report.setReportName(targetName + " @ " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        report.setResult("SUCCESS");
        report.setFailureSummary(null);
        report.setLogSource("API");
        report.setLogText(null);
        report.setAttachmentsJson("[]");
        report.setCreatedAt(now);
        report.setUpdatedAt(now);
        reportMapper.insert(report);
        return new RunEnvelope(task, report);
    }

    RunStepComputation executeDefinition(
            ApiDefinitionEntity definition,
            String stepName,
            int stepOrder,
            Map<String, String> variables,
            ResolvedEnvironment environment
    ) {
        ApiRequestConfigInput config = ApiAutomationJsonSupport.read(definition.getRequestJson(), ApiRequestConfigInput.class,
                new ApiRequestConfigInput(definition.getHttpMethod(), definition.getPath(), 10000, List.of(), List.of(), List.of(),
                        new ApiRequestBodyInput("NONE", null, List.of(), null, null, null), emptyAuthConfig()));
        List<ApiAssertionInput> assertions = readAssertions(definition.getAssertionsJson());
        List<ApiProcessorInput> preProcessors = readPreProcessors(definition);
        List<ApiProcessorInput> postProcessors = readPostProcessors(definition);

        long started = System.currentTimeMillis();
        try {
            MutableRequestConfig requestConfig = toMutableRequestConfig(config);
            List<ApiProcessorResult> processorResults = new ArrayList<>();
            List<ApiExtractionResult> extractionResults = new ArrayList<>();

            processorExecutor.executeProcessors("PRE", preProcessors, definition.getWorkspaceId(), requestConfig, null, null, environment, variables, processorResults, extractionResults);

            ApiRequestConfigInput resolvedConfig = toRequestConfig(requestConfig);
            ApiRequestExecutionSupport.ResolvedRequest request = requestExecutionSupport.resolveRequest(resolvedConfig, environment, variables, normalizeAuth(resolvedConfig.authConfig()));
            ApiRequestExecutionSupport.SentRequestResult sentRequest = requestExecutionSupport.sendRequest(request, resolvedConfig, environment, variables);
            HttpResponse<String> response = sentRequest.response();
            long durationMs = System.currentTimeMillis() - started;

            ApiResponseSnapshot responseSnapshot = new ApiResponseSnapshot(
                    response.statusCode(),
                    requestExecutionSupport.flattenHeaders(response.headers().map()),
                    response.body(),
                    response.headers().firstValue("content-type").orElse(null)
            );
            ApiRequestSnapshot requestSnapshot = new ApiRequestSnapshot(
                    request.method(),
                    request.url(),
                    sentRequest.headers(),
                    defaultList(resolvedConfig.queryParams()),
                    defaultList(resolvedConfig.cookies()),
                    request.bodyConfig() == null ? null : request.bodyConfig().type(),
                    request.bodyConfig() == null ? null : request.bodyConfig().contentType(),
                    request.bodyConfig() == null ? List.of() : defaultList(request.bodyConfig().formItems()),
                    request.bodyConfig() == null ? null : request.bodyConfig().fileName(),
                    request.bodyConfig() == null ? null : request.bodyConfig().contentType(),
                    request.body()
            );
            processorExecutor.executeProcessors("POST", postProcessors, definition.getWorkspaceId(), requestConfig, requestSnapshot, responseSnapshot, environment, variables, processorResults, extractionResults);

            List<ApiAssertionResult> assertionResults = evaluateAssertions(assertions, requestSnapshot, responseSnapshot, durationMs, variables);
            boolean success = assertionResults.stream().allMatch(ApiAssertionResult::success);
            String errorMessage = success ? null : firstFailedMessage(assertionResults);
            ApiRunStepResultResponse result = new ApiRunStepResultResponse(
                    null,
                    null,
                    stepOrder,
                    stepName,
                    definition.getId(),
                    success,
                    durationMs,
                    requestSnapshot,
                    responseSnapshot,
                    assertionResults,
                    extractionResults,
                    processorResults,
                    errorMessage,
                    LocalDateTime.now()
            );
            return new RunStepComputation(success, result);
        } catch (IOException | InterruptedException exception) {
            Thread.currentThread().interrupt();
            long durationMs = System.currentTimeMillis() - started;
            ApiRunStepResultResponse result = new ApiRunStepResultResponse(
                    null,
                    null,
                    stepOrder,
                    stepName,
                    definition.getId(),
                    false,
                    durationMs,
                    null,
                    null,
                    List.of(),
                    List.of(),
                    List.of(),
                    exception.getMessage(),
                    LocalDateTime.now()
            );
            return new RunStepComputation(false, result);
        } catch (RuntimeException exception) {
            long durationMs = System.currentTimeMillis() - started;
            ApiRunStepResultResponse result = new ApiRunStepResultResponse(
                    null,
                    null,
                    stepOrder,
                    stepName,
                    definition.getId(),
                    false,
                    durationMs,
                    null,
                    null,
                    List.of(),
                    List.of(),
                    List.of(),
                    exception.getMessage(),
                    LocalDateTime.now()
            );
            return new RunStepComputation(false, result);
        }
    }

    RunStepComputation executeCase(
            ApiDefinitionCaseEntity apiCase,
            String stepName,
            int stepOrder,
            Map<String, String> variables,
            ResolvedEnvironment environment
    ) {
        ApiDefinitionEntity definition = requireDefinition(apiCase.getDefinitionId());
        ensureDefinitionInWorkspace(definition, apiCase.getWorkspaceId(), "Case definition must belong to the same workspace");
        ApiDefinitionEntity runtimeDefinition = new ApiDefinitionEntity();
        ApiRequestConfigInput requestConfig = readStoredRequestConfig(apiCase.getRequestJson(), definition.getHttpMethod(), definition.getPath());
        runtimeDefinition.setId(definition.getId());
        runtimeDefinition.setWorkspaceId(apiCase.getWorkspaceId());
        runtimeDefinition.setDefinitionName(apiCase.getCaseName());
        runtimeDefinition.setHttpMethod(requestConfig.method());
        runtimeDefinition.setPath(requestConfig.path());
        runtimeDefinition.setRequestJson(apiCase.getRequestJson());
        runtimeDefinition.setAssertionsJson(apiCase.getAssertionsJson());
        runtimeDefinition.setPreprocessorsJson(apiCase.getPreprocessorsJson());
        runtimeDefinition.setPostprocessorsJson(apiCase.getPostprocessorsJson());
        runtimeDefinition.setExtractorsJson("[]");
        return executeDefinition(runtimeDefinition, stepName, stepOrder, variables, environment);
    }

    List<RunStepComputation> executeScenarioSteps(
            List<ApiScenarioStepInput> steps,
            int[] stepOrder,
            Map<String, String> variables,
            ResolvedEnvironment environment,
            String workspaceCode,
            Long workspaceId,
            Long rootScenarioId,
            int nestingDepth,
            Set<String> onceOnlyKeys,
            ApiScenarioExecutionSupport.ScenarioExecutionPolicy policy
    ) {
        return scenarioExecutionSupport.executeScenarioSteps(
                steps,
                stepOrder,
                variables,
                environment,
                workspaceCode,
                workspaceId,
                rootScenarioId,
                nestingDepth,
                onceOnlyKeys,
                policy,
                new ApiScenarioExecutionSupport.ScenarioExecutionDelegate() {
                    @Override
                    public String normalizeScenarioStepType(ApiScenarioStepInput step) {
                    return ApiExecutionEngineSupport.this.normalizeScenarioStepType(step);
                }

                @Override
                public String normalizeScenarioStepRefType(ApiScenarioStepInput step) {
                    return ApiExecutionEngineSupport.this.normalizeScenarioStepRefType(step);
                }

                @Override
                public Long normalizeScenarioResourceId(ApiScenarioStepInput step) {
                        return ApiExecutionEngineSupport.this.normalizeScenarioResourceId(step);
                    }

                    @Override
                    public ApiDefinitionEntity requireDefinition(Long id) {
                        return ApiExecutionEngineSupport.this.requireDefinition(id);
                    }

                    @Override
                    public ApiDefinitionCaseEntity requireCase(Long id) {
                        return ApiExecutionEngineSupport.this.requireCase(id);
                    }

                    @Override
                    public ApiScenarioEntity requireScenario(Long id) {
                        return ApiExecutionEngineSupport.this.requireScenario(id);
                    }

                    @Override
                    public void validateReadable(Long workspaceId, String workspaceCode, String message) {
                        ApiExecutionEngineSupport.this.validateReadable(workspaceId, workspaceCode, message);
                    }

                    @Override
                    public List<ApiScenarioStepInput> readScenarioSteps(String json) {
                        return ApiAutomationFormatSupport.readScenarioSteps(json);
                    }

                    @Override
                    public RunStepComputation executeDefinition(
                            ApiDefinitionEntity definition,
                            String stepName,
                            int stepOrder,
                            Map<String, String> variables,
                            ResolvedEnvironment environment
                    ) {
                        return ApiExecutionEngineSupport.this.executeDefinition(definition, stepName, stepOrder, variables, environment);
                    }

                    @Override
                    public RunStepComputation executeCase(
                            ApiDefinitionCaseEntity apiCase,
                            String stepName,
                            int stepOrder,
                            Map<String, String> variables,
                            ResolvedEnvironment environment
                    ) {
                        return ApiExecutionEngineSupport.this.executeCase(apiCase, stepName, stepOrder, variables, environment);
                    }

                    @Override
                    public RunStepComputation executeCustomRequestStep(
                            ApiScenarioStepInput step,
                            int stepOrder,
                            Map<String, String> variables,
                            ResolvedEnvironment environment,
                            Long workspaceId
                    ) {
                        return ApiExecutionEngineSupport.this.executeCustomRequestStep(step, stepOrder, variables, environment, workspaceId);
                    }
                }
        );
    }

    private RunStepComputation executeCustomRequestStep(
            ApiScenarioStepInput step,
            int stepOrder,
            Map<String, String> variables,
            ResolvedEnvironment environment,
            Long workspaceId
    ) {
        ApiRequestConfigInput requestConfig = step.requestConfig();
        if (requestConfig == null) {
            throw new BadRequestException("Custom request step requires request config");
        }
        ApiDefinitionEntity runtimeDefinition = new ApiDefinitionEntity();
        runtimeDefinition.setId(null);
        runtimeDefinition.setWorkspaceId(workspaceId);
        runtimeDefinition.setDefinitionName(blankToFallback(step.stepName(), requestConfig.method() + " " + requestConfig.path()));
        runtimeDefinition.setHttpMethod(Optional.ofNullable(requestConfig.method()).orElse("GET").trim().toUpperCase(Locale.ROOT));
        runtimeDefinition.setPath(Optional.ofNullable(requestConfig.path()).orElse(""));
        runtimeDefinition.setRequestJson(ApiAutomationJsonSupport.toJson(requestConfig, "Failed to serialize custom request"));
        runtimeDefinition.setAssertionsJson(ApiAutomationJsonSupport.toJson(defaultList(step.assertions()), "Failed to serialize custom request assertions"));
        runtimeDefinition.setPreprocessorsJson(ApiAutomationJsonSupport.toJson(normalizeProcessors(step.preProcessors(), "PRE"),
                "Failed to serialize custom request preprocessors"));
        runtimeDefinition.setPostprocessorsJson(ApiAutomationJsonSupport.toJson(normalizeProcessors(step.postProcessors(), "POST"),
                "Failed to serialize custom request postprocessors"));
        runtimeDefinition.setExtractorsJson("[]");
        return executeDefinition(runtimeDefinition, runtimeDefinition.getDefinitionName(), stepOrder, variables, environment);
    }

    private List<ApiAssertionResult> evaluateAssertions(
            List<ApiAssertionInput> assertions,
            ApiRequestSnapshot request,
            ApiResponseSnapshot response,
            long durationMs,
            Map<String, String> variables
    ) {
        return assertionEvaluator.evaluate(assertions, request, response, durationMs, variables);
    }

    void persistStep(ReportEntity report, Long workspaceId, RunStepComputation computation) {
        runResultPersistenceSupport.persistStep(report, workspaceId, computation);
    }

    void finalizeRunDefinition(ApiDefinitionEntity definition, boolean success, TaskEntity task, ReportEntity report, RunStepComputation step) {
        runFinalizerSupport.finalizeRunDefinition(definition, success, task, report, step);
    }

    void finalizeRunCase(ApiDefinitionCaseEntity apiCase, boolean success, TaskEntity task, ReportEntity report, RunStepComputation step) {
        runFinalizerSupport.finalizeRunCase(apiCase, success, task, report, step);
    }

    void finalizeRunScenario(ApiScenarioEntity scenario, boolean success, String failureSummary, TaskEntity task, ReportEntity report) {
        runFinalizerSupport.finalizeRunScenario(scenario, success, failureSummary, task, report);
    }

    void finalizeRunTaskAndReport(TaskEntity task, ReportEntity report, String result, String failureSummary) {
        runFinalizerSupport.finalizeRunTaskAndReport(task, report, result, failureSummary);
    }

    void persistCaseRunHistory(
            ApiDefinitionCaseEntity apiCase,
            ReportEntity report,
            RunStepComputation step,
            Long environmentId,
            Long variableSetId,
            String contextSnapshotJson
    ) {
        runResultPersistenceSupport.persistCaseRunHistory(apiCase, report, step, environmentId, variableSetId, contextSnapshotJson);
    }

    private String extractJsonValue(String body, String expression) throws IOException {
        if (body == null || body.isBlank()) {
            return "";
        }
        JsonNode current = OBJECT_MAPPER.readTree(body);
        String normalized = Optional.ofNullable(expression).orElse("").trim();
        if (normalized.startsWith("$.")) {
            normalized = normalized.substring(2);
        } else if (normalized.startsWith("$")) {
            normalized = normalized.substring(1);
        }
        if (normalized.isBlank()) {
            return current.isValueNode() ? current.asText() : current.toString();
        }
        for (String segment : normalized.split("\\.")) {
            Matcher matcher = Pattern.compile("([\\w-]+)(\\[(\\d+)])?").matcher(segment);
            if (!matcher.matches()) {
                return "";
            }
            current = current.path(matcher.group(1));
            if (matcher.group(3) != null) {
                current = current.path(Integer.parseInt(matcher.group(3)));
            }
        }
        return current.isMissingNode() || current.isNull() ? "" : (current.isValueNode() ? current.asText() : current.toString());
    }

    private String extractValue(ApiResponseSnapshot response, String sourceType, String expression) throws IOException {
        String type = Optional.ofNullable(sourceType).orElse("").trim().toUpperCase();
        return switch (type) {
            case "BODY_JSONPATH" -> extractJsonValue(response.body(), expression);
            case "HEADER" -> Optional.ofNullable(response.headers().get(expression)).orElse("");
            case "STATUS_CODE" -> String.valueOf(response.statusCode());
            default -> throw new BadRequestException("Unsupported extractor type: " + type);
        };
    }

    String firstFailedMessage(List<ApiAssertionResult> results) {
        return assertionSupport.firstFailedMessage(results);
    }

    private List<ApiProcessorInput> readPreProcessors(ApiDefinitionEntity entity) {
        return normalizeProcessors(ApiAutomationFormatSupport.readProcessorsJson(entity.getPreprocessorsJson()), "PRE");
    }

    private List<ApiProcessorInput> readPostProcessors(ApiDefinitionEntity entity) {
        return normalizePostProcessors(
                ApiAutomationFormatSupport.readProcessorsJson(entity.getPostprocessorsJson()),
                ApiAutomationFormatSupport.readExtractors(entity.getExtractorsJson())
        );
    }

    private List<ApiScenarioAssertionInput> normalizeScenarioAssertions(List<ApiScenarioAssertionInput> assertions) {
        List<ApiScenarioAssertionInput> normalized = new ArrayList<>();
        int index = 0;
        for (ApiScenarioAssertionInput assertion : defaultList(assertions)) {
            if (assertion == null || Boolean.FALSE.equals(assertion.enabled())) {
                continue;
            }
            String assertionType = blankToFallback(assertion.assertionType(), "ALL_STEPS_PASSED").toUpperCase(Locale.ROOT);
            String operator = blankToFallback(assertion.operator(), defaultScenarioAssertionOperator(assertionType)).toUpperCase(Locale.ROOT);
            normalized.add(new ApiScenarioAssertionInput(
                    blankToFallback(assertion.id(), "scenario-assertion-" + index++),
                    blankToFallback(assertion.name(), defaultScenarioAssertionName(assertionType)),
                    assertionType,
                    operator,
                    Optional.ofNullable(assertion.expectedValue()).orElse(""),
                    true
            ));
        }
        return normalized;
    }

    List<ApiAssertionResult> evaluateScenarioAssertions(
            List<ApiScenarioAssertionInput> assertions,
            List<ApiRunStepResultResponse> responses
    ) {
        List<ApiAssertionResult> results = new ArrayList<>();
        int failedCount = (int) defaultList(responses).stream().filter(step -> !step.success()).count();
        int stepCount = defaultList(responses).size();
        long totalDuration = defaultList(responses).stream()
                .map(ApiRunStepResultResponse::durationMs)
                .filter(value -> value != null)
                .mapToLong(Long::longValue)
                .sum();
        for (ApiScenarioAssertionInput assertion : normalizeScenarioAssertions(assertions)) {
            String type = blankToFallback(assertion.assertionType(), "ALL_STEPS_PASSED").toUpperCase(Locale.ROOT);
            String actual = switch (type) {
                case "FAILED_COUNT_EQUALS", "FAILED_COUNT_LTE" -> String.valueOf(failedCount);
                case "TOTAL_DURATION_LT" -> String.valueOf(totalDuration);
                case "STEP_COUNT_EQUALS" -> String.valueOf(stepCount);
                default -> failedCount == 0 ? "true" : "false";
            };
            String expected = switch (type) {
                case "ALL_STEPS_PASSED" -> "true";
                default -> Optional.ofNullable(assertion.expectedValue()).orElse("0");
            };
            String condition = scenarioAssertionCondition(type, assertion.operator());
            ApiAssertionSupport.ApiAssertionComparison comparison = assertionSupport.compareValue(actual, condition, expected);
            results.add(new ApiAssertionResult(
                    assertion.id(),
                    "SCENARIO",
                    assertion.name(),
                    type,
                    condition,
                    expected,
                    actual,
                    comparison.success(),
                    comparison.message()
            ));
        }
        return results;
    }

    private String scenarioAssertionCondition(String assertionType, String operator) {
        String type = Optional.ofNullable(assertionType).orElse("").trim().toUpperCase(Locale.ROOT);
        if ("ALL_STEPS_PASSED".equals(type)) {
            return "EQUALS";
        }
        if ("FAILED_COUNT_LTE".equals(type)) {
            return "LT_OR_EQUALS";
        }
        if ("TOTAL_DURATION_LT".equals(type)) {
            return "LT";
        }
        return assertionSupport.normalizeAssertionCondition(operator, defaultScenarioAssertionOperator(type));
    }

    private String defaultScenarioAssertionOperator(String assertionType) {
        return switch (Optional.ofNullable(assertionType).orElse("").trim().toUpperCase(Locale.ROOT)) {
            case "FAILED_COUNT_LTE" -> "LT_OR_EQUALS";
            case "TOTAL_DURATION_LT" -> "LT";
            default -> "EQUALS";
        };
    }

    private String defaultScenarioAssertionName(String assertionType) {
        return switch (Optional.ofNullable(assertionType).orElse("").trim().toUpperCase(Locale.ROOT)) {
            case "FAILED_COUNT_EQUALS" -> "Failed count equals";
            case "FAILED_COUNT_LTE" -> "Failed count less than or equals";
            case "TOTAL_DURATION_LT" -> "Total duration less than";
            case "STEP_COUNT_EQUALS" -> "Step count equals";
            default -> "All steps passed";
        };
    }

    private void validateReadable(Long workspaceId, String workspaceCode, String message) {
        workspaceScopeSupport.validateReadable(workspaceId, workspaceCode, message);
    }

    ApiDefinitionEntity requireDefinition(Long id) {
        ApiDefinitionEntity entity = definitionMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("API definition not found");
        }
        return entity;
    }

    ApiDefinitionCaseEntity requireCase(Long id) {
        ApiDefinitionCaseEntity entity = caseMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("API case not found");
        }
        return entity;
    }

    ApiScenarioEntity requireScenario(Long id) {
        ApiScenarioEntity entity = scenarioMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("API scenario not found");
        }
        return entity;
    }

    private void ensureDefinitionInWorkspace(ApiDefinitionEntity definition, Long workspaceId, String message) {
        if (!definition.getWorkspaceId().equals(workspaceId)) {
            throw new BadRequestException(message);
        }
    }

    private ApiRequestConfigInput readStoredRequestConfig(String json, String methodFallback, String pathFallback) {
        return ApiAutomationJsonSupport.read(json, ApiRequestConfigInput.class,
                new ApiRequestConfigInput(methodFallback, pathFallback, 10000, List.of(), List.of(), List.of(),
                        new ApiRequestBodyInput("NONE", null, List.of(), null, null, null), emptyAuthConfig()));
    }

    private String normalizeScenarioStepType(ApiScenarioStepInput step) {
        String rawType = blankToNull(step.stepType());
        if (rawType == null) {
            String resourceType = Optional.ofNullable(step.resourceType()).orElse(SCENARIO_RESOURCE_TYPE_DEFINITION).trim().toUpperCase(Locale.ROOT);
            rawType = SCENARIO_RESOURCE_TYPE_CASE.equals(resourceType) ? SCENARIO_STEP_API_CASE : SCENARIO_STEP_API;
        }
        String normalized = rawType.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case SCENARIO_RESOURCE_TYPE_DEFINITION -> SCENARIO_STEP_API;
            case SCENARIO_RESOURCE_TYPE_CASE -> SCENARIO_STEP_API_CASE;
            case SCENARIO_STEP_API, SCENARIO_STEP_API_CASE, SCENARIO_STEP_CUSTOM_REQUEST, SCENARIO_STEP_API_SCENARIO,
                 SCENARIO_STEP_IF_CONTROLLER, SCENARIO_STEP_LOOP_CONTROLLER, SCENARIO_STEP_ONCE_ONLY_CONTROLLER,
                 SCENARIO_STEP_CONSTANT_TIMER, SCENARIO_STEP_SCRIPT -> normalized;
            default -> throw new BadRequestException("Unsupported scenario step type: " + normalized);
        };
    }

    private String normalizeScenarioResourceTypeForStep(String stepType) {
        return switch (stepType) {
            case SCENARIO_STEP_API -> SCENARIO_RESOURCE_TYPE_DEFINITION;
            case SCENARIO_STEP_API_CASE -> SCENARIO_RESOURCE_TYPE_CASE;
            default -> null;
        };
    }

    private String normalizeScenarioStepRefType(ApiScenarioStepInput step) {
        String raw = blankToNull(step.refType());
        if (raw != null) {
            String normalized = raw.toUpperCase(Locale.ROOT);
            if (SCENARIO_STEP_REF_COPY.equals(normalized) || SCENARIO_STEP_REF_REF.equals(normalized) || SCENARIO_STEP_REF_DIRECT.equals(normalized)) {
                return normalized;
            }
        }
        String stepType = normalizeScenarioStepType(step);
        if (SCENARIO_STEP_API.equals(stepType) || SCENARIO_STEP_API_CASE.equals(stepType) || SCENARIO_STEP_API_SCENARIO.equals(stepType)) {
            return SCENARIO_STEP_REF_REF;
        }
        return SCENARIO_STEP_REF_DIRECT;
    }

    private Long normalizeScenarioResourceId(ApiScenarioStepInput step) {
        Long resourceId = step.resourceId();
        if (resourceId == null) {
            throw new BadRequestException("Scenario step resource cannot be blank");
        }
        return resourceId;
    }

    private MutableRequestConfig toMutableRequestConfig(ApiRequestConfigInput config) {
        return new MutableRequestConfig(
                Optional.ofNullable(config.method()).orElse("GET"),
                Optional.ofNullable(config.path()).orElse(""),
                config.timeoutMs(),
                new ArrayList<>(defaultList(config.queryParams())),
                new ArrayList<>(defaultList(config.headers())),
                new ArrayList<>(defaultList(config.cookies())),
                config.body() == null ? new ApiRequestBodyInput("NONE", null, List.of(), null, null, null) : config.body(),
                normalizeAuth(config.authConfig()),
                config.connectTimeoutMs(),
                config.followRedirects()
        );
    }

    private ApiRequestConfigInput toRequestConfig(MutableRequestConfig config) {
        return new ApiRequestConfigInput(
                config.method(),
                config.path(),
                config.timeoutMs(),
                config.queryParams(),
                config.headers(),
                config.cookies(),
                config.body(),
                config.authConfig(),
                List.of(),
                config.connectTimeoutMs(),
                config.followRedirects()
        );
    }

}

