package com.company.autoplatform.apiautomation;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.company.autoplatform.apiautomation.ApiAutomationFormatSupport.*;
import static com.company.autoplatform.apiautomation.ApiAutomationModels.*;

/**
 * Builds local-runner payload fragments for {@link ApiExecutionDomainService}.
 */
@Component
public class ApiLocalRunnerPayloadBuilder {

    private static final int MAX_SCENARIO_LOOP_COUNT = 999;
    private static final int MAX_SCENARIO_THREAD_COUNT = 10;

    private final ApiDefinitionCaseMapper caseMapper;

    public ApiLocalRunnerPayloadBuilder(ApiDefinitionCaseMapper caseMapper) {
        this.caseMapper = caseMapper;
    }

Map<String, Object> buildApiLocalRunnerTimeoutPolicy(ApiScenarioEntity scenario) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("taskTimeoutMs", scenario.getGlobalTimeoutMs() == null || scenario.getGlobalTimeoutMs() <= 0 ? 300000 : scenario.getGlobalTimeoutMs());
    values.put("requestTimeoutMs", 30000);
    values.put("scriptTimeoutMs", 1000);
    values.put("stepFailureRetryCount", scenario.getStepFailureRetryCount() == null ? 0 : scenario.getStepFailureRetryCount());
    values.put("defaultStepWaitMs", scenario.getDefaultStepWaitMs() == null ? 0 : scenario.getDefaultStepWaitMs());
    return values;
}

Map<String, Object> buildApiLocalRunnerCaseTimeoutPolicy(ApiExecutionRuntimeModels.ResolvedEnvironment environment) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("taskTimeoutMs", 300000);
    values.put("requestTimeoutMs", environment == null || environment.timeoutMs() == null ? 30000 : environment.timeoutMs());
    values.put("scriptTimeoutMs", 1000);
    values.put("stepFailureRetryCount", 0);
    values.put("defaultStepWaitMs", 0);
    return values;
}

Map<String, Object> buildApiLocalRunnerEnvironmentSnapshot(
        Long environmentId,
        ApiExecutionRuntimeModels.ResolvedEnvironment environment
) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("environmentId", environmentId);
    values.put("baseUrl", environment == null ? null : environment.baseUrl());
    values.put("timeoutMs", environment == null ? null : environment.timeoutMs());
    values.put("defaultServiceKey", environment == null ? null : environment.defaultServiceKey());
    values.put("services", environment == null ? List.of() : environment.services());
    values.put("mockApplicationId", environment == null ? null : environment.mockApplicationId());
    values.put("mockApplicationCode", environment == null ? null : environment.mockApplicationCode());
    values.put("mockBaseUrl", environment == null ? null : environment.mockBaseUrl());
    values.put("mockReleaseId", environment == null ? null : environment.mockReleaseId());
    values.put("mockReleaseVersion", environment == null ? null : environment.mockReleaseVersion());
    values.put("mockExecutionToken", environment == null ? null : environment.mockExecutionToken());
    return values;
}

Map<String, Object> buildApiLocalRunnerVariableSnapshot(Long variableSetId, Map<String, String> variables) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("variableSetId", variableSetId);
    values.put("variables", variables == null ? Map.of() : new LinkedHashMap<>(variables));
    return values;
}

Map<String, Object> buildApiLocalRunnerCasePayload(
        ApiDefinitionCaseEntity apiCase,
        ApiLocalRunnerPayloadSupport.ArtifactCollector artifactCollector
) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("apiCaseSnapshot", ApiLocalRunnerPayloadSupport.buildApiCaseSnapshot(apiCase, artifactCollector));
    Map<String, Object> runOptions = new LinkedHashMap<>();
    runOptions.put("formalReport", true);
    runOptions.put("debugMode", false);
    payload.put("runOptions", runOptions);
    return payload;
}

Map<String, Object> buildApiLocalRunnerScenarioPayload(
        ApiScenarioEntity scenario,
        ApiRunRequest request,
        ApiLocalRunnerPayloadSupport.ArtifactCollector artifactCollector
) {
    Map<String, Object> scenarioSnapshot = new LinkedHashMap<>();
    scenarioSnapshot.put("scenarioId", scenario.getId());
    scenarioSnapshot.put("scenarioName", scenario.getScenarioName());
    scenarioSnapshot.put("steps", ApiLocalRunnerPayloadSupport.buildScenarioSteps(
            readScenarioSteps(scenario.getStepsJson()),
            Boolean.TRUE.equals(scenario.getContinueOnFailure()),
            caseMapper,
            artifactCollector
    ));
    scenarioSnapshot.put("assertions", readScenarioAssertions(scenario.getScenarioAssertionsJson()));

    Map<String, Object> runOptions = new LinkedHashMap<>();
    runOptions.put("stopOnFirstFailure", !Boolean.TRUE.equals(scenario.getContinueOnFailure()));
    runOptions.put("formalReport", true);
    runOptions.put("debugMode", false);
    runOptions.put("loopCount", normalizeScenarioLoopCount(request.loopCount()));
    runOptions.put("threadCount", normalizeScenarioThreadCount(request.threadCount()));

    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("scenarioSnapshot", scenarioSnapshot);
    payload.put("runOptions", runOptions);
    return payload;
}

boolean isLocalRunnerRun(String runOn) {
    String normalized = blankToNull(runOn);
    return "LOCAL".equalsIgnoreCase(normalized) || "LOCAL_RUNNER".equalsIgnoreCase(normalized);
}

int normalizeScenarioLoopCount(Integer value) {
    if (value == null || value < 1) {
        return 1;
    }
    return Math.min(MAX_SCENARIO_LOOP_COUNT, value);
}

int normalizeScenarioThreadCount(Integer value) {
    if (value == null || value < 1) {
        return 1;
    }
    return Math.min(MAX_SCENARIO_THREAD_COUNT, value);
}
}
