package com.company.autoplatform.webuiautomation;

import com.company.autoplatform.common.BadRequestException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.*;

/**
 * Builds local-runner payload fragments (case snapshot, artifact refs, environment/variable snapshots)
 * for {@link WebUiExecutionDomainService}.
 */
@Component
public class WebUiLocalRunnerPayloadSupport {

    private final WebUiLocatorContextSupport locatorContextSupport;
    private final WebUiUploadArtifactBindingSupport uploadArtifactBindingSupport;
    private final WebUiExecutionContextSupport executionContextSupport;

    public WebUiLocalRunnerPayloadSupport(
            WebUiLocatorContextSupport locatorContextSupport,
            WebUiUploadArtifactBindingSupport uploadArtifactBindingSupport,
            WebUiExecutionContextSupport executionContextSupport
    ) {
        this.locatorContextSupport = locatorContextSupport;
        this.uploadArtifactBindingSupport = uploadArtifactBindingSupport;
        this.executionContextSupport = executionContextSupport;
    }

Map<String, Object> buildLocalRunnerCaseSnapshot(
        WebUiRunEntity run,
        WebUiCaseEntity webCase,
        RunProfile profile,
        List<WebUiCaseStepEntity> runtimeSteps
) {
    return Map.of(
            "formalRunId", run.getId(),
            "caseId", webCase.getId(),
            "caseName", webCase.getCaseName(),
            "baseUrl", profile.baseUrl() == null ? "" : profile.baseUrl(),
            "browserType", profile.browserType(),
            "headless", profile.headless(),
            "defaultTimeoutMs", profile.defaultTimeoutMs(),
            "steps", runtimeSteps.stream()
                    .map(step -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("id", step.getId());
                        item.put("stepId", String.valueOf(step.getId() == null ? step.getSortOrder() : step.getId()));
                        item.put("stepName", step.getStepName());
                        item.put("stepType", step.getStepType());
                        item.put("locatorType", step.getLocatorType());
                        item.put("locatorValue", step.getLocatorValue());
                        item.put("framePath", locatorContextSupport.framePath(step.getLocatorContextJson()));
                        item.put("shadowPath", locatorContextSupport.shadowPath(step.getLocatorContextJson()));
                        item.put("inputValue", step.getInputValue());
                        item.put("timeoutMs", step.getTimeoutMs());
                        item.put("continueOnFailure", Boolean.TRUE.equals(step.getContinueOnFailure()));
                        item.put("screenshotPolicy", step.getScreenshotPolicy());
                        item.put("enabled", true);
                        item.put("sortOrder", step.getSortOrder());
                        return item;
                    })
                    .toList()
    );
}

List<Map<String, Object>> buildLocalRunnerArtifactRefs(
        List<WebUiCaseStepEntity> runtimeSteps,
        List<Map<String, Object>> requestArtifactRefs
) {
    Map<String, Map<String, Object>> refsById = new LinkedHashMap<>();
    for (WebUiCaseStepEntity step : runtimeSteps) {
        Map<String, Object> artifactRef = buildArtifactRefFromUploadBinding(step);
        String fileId = artifactRefFileId(artifactRef);
        if (fileId != null) {
            refsById.put(fileId, artifactRef);
        }
    }
    if (requestArtifactRefs != null) {
        for (Map<String, Object> artifactRef : requestArtifactRefs) {
            String fileId = artifactRefFileId(artifactRef);
            if (fileId != null) {
                refsById.put(fileId, new LinkedHashMap<>(artifactRef));
            }
        }
    }
    Map<String, Map<String, Object>> referencedRefs = new LinkedHashMap<>();
    for (WebUiCaseStepEntity step : runtimeSteps) {
        if (step == null || !isFileUploadStep(step)) {
            continue;
        }
        String fileId = artifactReferenceFileId(step.getInputValue());
        if (fileId == null) {
            continue;
        }
        Map<String, Object> artifactRef = refsById.get(fileId);
        if (artifactRef != null) {
            referencedRefs.putIfAbsent(fileId, artifactRef);
        } else {
            throw new BadRequestException("File upload artifact is missing: " + fileId);
        }
    }
    return List.copyOf(referencedRefs.values());
}

Map<String, Object> buildArtifactRefFromUploadBinding(WebUiCaseStepEntity step) {
    if (step == null || !isFileUploadStep(step)) {
        return null;
    }
    WebUiUploadArtifactBinding binding = uploadArtifactBindingSupport.read(step.getUploadArtifactJson());
    if (binding == null) {
        return null;
    }
    LinkedHashMap<String, Object> artifactRef = new LinkedHashMap<>();
    artifactRef.put("fileId", binding.fileId());
    artifactRef.put("artifactId", binding.fileId());
    artifactRef.put("fileName", binding.fileName());
    artifactRef.put("contentType", binding.contentType());
    artifactRef.put("contentBase64", binding.contentBase64());
    artifactRef.put("size", binding.size());
    return artifactRef;
}

boolean isFileUploadStep(WebUiCaseStepEntity step) {
    return step != null
            && ("FILE_UPLOAD".equalsIgnoreCase(step.getStepType())
            || "FILE_PICKER".equalsIgnoreCase(step.getStepType()));
}

String artifactRefFileId(Map<String, Object> artifactRef) {
    if (artifactRef == null) {
        return null;
    }
    String fileId = stringValue(artifactRef.get("fileId"));
    if (fileId != null) {
        return fileId;
    }
    fileId = stringValue(artifactRef.get("artifactId"));
    if (fileId != null) {
        return fileId;
    }
    return stringValue(artifactRef.get("id"));
}

String artifactReferenceFileId(String inputValue) {
    String value = blankToNull(inputValue);
    if (value == null || !value.regionMatches(true, 0, "artifact:", 0, "artifact:".length())) {
        return null;
    }
    return blankToNull(value.substring("artifact:".length()));
}

Map<String, Object> buildLocalRunnerEnvironmentSnapshot(RunProfile profile) {
    LinkedHashMap<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("environmentId", profile.environmentId());
    snapshot.put("environmentName", profile.environmentName());
    snapshot.put("baseUrl", profile.baseUrl());
    snapshot.put("browserType", profile.browserType());
    snapshot.put("headless", profile.headless());
    snapshot.put("defaultTimeoutMs", profile.defaultTimeoutMs());
    WebUiExecutionContextSupport.ExecutionContextSnapshot contextSnapshot =
            executionContextSupport.readExecutionContextSnapshot(profile.contextSnapshotJson());
    WebUiExecutionContextSupport.MockSnapshot mock = contextSnapshot == null ? null : contextSnapshot.mock();
    snapshot.put("mockApplicationId", mock == null ? null : mock.id());
    snapshot.put("mockApplicationCode", mock == null ? null : mock.appCode());
    snapshot.put("mockBaseUrl", mock == null ? null : mock.baseUrl());
    snapshot.put("mockReleaseId", mock == null ? null : mock.releaseId());
    snapshot.put("mockReleaseVersion", mock == null ? null : mock.releaseVersion());
    snapshot.put("mockExecutionToken", profile.mockExecutionToken());
    return snapshot;
}

Map<String, Object> buildLocalRunnerVariableSnapshot(RunProfile profile) {
    LinkedHashMap<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("variableSetId", profile.variableSetId());
    snapshot.put("variableSetName", profile.variableSetName());
    snapshot.put("variables", executionContextSupport.maskVariables(profile.variables()));
    return snapshot;
}

    private String stringValue(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isBlank() ? null : text;
    }
}
