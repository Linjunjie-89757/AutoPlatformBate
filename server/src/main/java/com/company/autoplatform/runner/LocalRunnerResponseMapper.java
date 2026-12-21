package com.company.autoplatform.runner;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.company.autoplatform.runner.LocalRunnerModels.*;

/**
 * Response mapping and snapshot helpers for {@link LocalRunnerService}.
 */
@Component
public class LocalRunnerResponseMapper {

    private static final String ASSIGNED = "ASSIGNED";
    private static final String RUNNING = "RUNNING";
    private static final int TASK_DETAIL_LOG_LIMIT = 200;

    private final LocalRunnerTaskLogMapper taskLogMapper;
    private final ObjectMapper objectMapper;

    public LocalRunnerResponseMapper(LocalRunnerTaskLogMapper taskLogMapper, ObjectMapper objectMapper) {
        this.taskLogMapper = taskLogMapper;
        this.objectMapper = objectMapper;
    }

Map<String, Object> buildHeartbeatSessionSnapshot(RunnerHealthPayload payload) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    if (payload.session() != null) {
        snapshot.putAll(payload.session());
    }
    String currentTaskId = blankToNull(payload.currentTaskId());
    if (currentTaskId != null) {
        snapshot.put("currentTaskId", currentTaskId);
    }
    String currentRunId = blankToNull(payload.currentRunId());
    if (currentRunId != null) {
        snapshot.put("currentRunId", currentRunId);
    }
    if (payload.queueSize() != null) {
        snapshot.put("queueSize", Math.max(0, payload.queueSize()));
    }
    return snapshot;
}

RunnerNodeSummaryResponse toRunnerNodeSummary(
        LocalRunnerNodeEntity node,
        LocalDateTime now,
        Duration offlineThreshold,
        List<LocalRunnerTaskEntity> activeTasks,
        String requestedTaskType,
        Integer requestedResourceCost
) {
    Long secondsSinceHeartbeat = node.getLastHeartbeatAt() == null
            ? null
            : Math.max(0, Duration.between(node.getLastHeartbeatAt(), now).toSeconds());
    boolean offline = secondsSinceHeartbeat == null
            || secondsSinceHeartbeat > offlineThreshold.toSeconds()
            || "OFFLINE".equalsIgnoreCase(blankToNull(node.getStatus()));
    List<String> capabilities = readStringList(node.getCapabilitiesJson());
    String unselectableReason = resolveUnselectableReason(
            offline,
            capabilities,
            readMap(node.getResourceJson()),
            requestedTaskType,
            requestedResourceCost
    );
    return new RunnerNodeSummaryResponse(
            node.getRunnerId(),
            node.getRunnerName(),
            node.getStatus(),
            node.getRunnerVersion(),
            node.getProtocolVersion(),
            capabilities,
            readMap(node.getResourceJson()),
            readMap(node.getBrowserJson()),
            readMap(node.getSessionJson()),
            node.getLastHeartbeatAt(),
            secondsSinceHeartbeat,
            offline,
            toActiveTaskSummaries(activeTasks, now),
            unselectableReason == null,
            unselectableReason
    );
}

String resolveUnselectableReason(
        boolean offline,
        List<String> capabilities,
        Map<String, Object> resource,
        String requestedTaskType,
        Integer requestedResourceCost
) {
    if (offline) {
        return "Runner is offline";
    }
    String taskType = blankToNull(requestedTaskType);
    if (taskType != null && !isTaskAllowedForCapabilities(taskType, capabilities)) {
        return "Runner does not support task type: " + taskType;
    }
    int resourceCost = defaultResourceCost(requestedResourceCost);
    if (resourceCost > 0 && resourceCost > resolveAvailableSlots(resource)) {
        return "Insufficient resource slots";
    }
    return null;
}

List<RunnerActiveTaskSummary> toActiveTaskSummaries(List<LocalRunnerTaskEntity> tasks, LocalDateTime now) {
    return (tasks == null ? List.<LocalRunnerTaskEntity>of() : tasks).stream()
            .filter(task -> ASSIGNED.equals(normalizeStatus(task.getStatus(), "")) || RUNNING.equals(normalizeStatus(task.getStatus(), "")))
            .map(task -> toActiveTaskSummary(task, now))
            .toList();
}

RunnerActiveTaskSummary toActiveTaskSummary(LocalRunnerTaskEntity task, LocalDateTime now) {
    LocalDateTime runningFrom = task.getStartedAt() == null ? task.getAssignedAt() : task.getStartedAt();
    Long runningSeconds = runningFrom == null ? null : Math.max(0, Duration.between(runningFrom, now).toSeconds());
    return new RunnerActiveTaskSummary(
            task.getRunId(),
            task.getTaskType(),
            task.getStatus(),
            task.getCurrentStage(),
            task.getProgressPercent(),
            task.getResourceCost(),
            task.getAssignedAt(),
            task.getStartedAt(),
            task.getLastReportedAt(),
            runningSeconds
    );
}

public RunnerTaskEnvelope toEnvelope(LocalRunnerTaskEntity task) {
    return new RunnerTaskEnvelope(
            task.getRunId(),
            task.getTaskType(),
            task.getExecutionLocation(),
            task.getExecutionToken(),
            task.getRunnerId(),
            task.getWorkspaceCode(),
            task.getUserId(),
            task.getProtocolVersion(),
            task.getPriority(),
            task.getResourceCost(),
            task.getCreatedAt(),
            task.getDeadlineAt(),
            readMap(task.getTimeoutPolicyJson()),
            readMap(task.getEnvironmentSnapshotJson()),
            readMap(task.getVariableSnapshotJson()),
            readMap(task.getScriptSnapshotJson()),
            readListMap(task.getArtifactRefsJson()),
            readListMap(task.getMaskingRulesJson()),
            readMap(task.getScreenshotPolicyJson()),
            readMap(task.getPayloadJson())
    );
}

RunnerTaskDetailResponse toTaskDetail(LocalRunnerTaskEntity task) {
    return new RunnerTaskDetailResponse(
            task.getRunId(),
            task.getTaskType(),
            task.getRunnerId(),
            task.getStatus(),
            task.getCurrentStage(),
            new Progress(
                    task.getProgressCurrent(),
                    task.getProgressTotal(),
                    task.getProgressPercent()
            ),
            task.getStatusMessage(),
            task.getErrorMessage(),
            task.getAssignedAt(),
            task.getStartedAt(),
            task.getCompletedAt(),
            task.getLastReportedAt(),
            toEnvelope(task),
            readMap(task.getResultJson()),
            recentTaskLogs(task.getRunId())
    );
}

List<RunnerTaskLogEntry> recentTaskLogs(String runId) {
    List<LocalRunnerTaskLogEntity> logs = taskLogMapper.selectList(new LambdaQueryWrapper<LocalRunnerTaskLogEntity>()
            .eq(LocalRunnerTaskLogEntity::getRunId, runId)
            .orderByAsc(LocalRunnerTaskLogEntity::getSequenceNo)
            .orderByAsc(LocalRunnerTaskLogEntity::getLoggedAt)
            .last("LIMIT " + TASK_DETAIL_LOG_LIMIT));
    return (logs == null ? List.<LocalRunnerTaskLogEntity>of() : logs).stream()
            .map(this::toTaskLogEntry)
            .toList();
}

RunnerTaskLogEntry toTaskLogEntry(LocalRunnerTaskLogEntity log) {
    return new RunnerTaskLogEntry(
            log.getSequenceNo(),
            blankToDefault(log.getLevel(), "INFO"),
            blankToNull(log.getMessage()),
            blankToNull(log.getStepId()),
            readMap(log.getDataJson()),
            log.getLoggedAt()
    );
}

Map<String, Object> buildForcedTerminalResult(
        LocalRunnerTaskEntity task,
        String errorMessage,
        LocalDateTime now
) {
    Map<String, Object> stepResult = new LinkedHashMap<>();
    stepResult.put("stepId", "local-runner-terminal");
    stepResult.put("stepName", "Local Runner terminal state");
    stepResult.put("status", "FAILED");
    stepResult.put("durationMs", 0);
    stepResult.put("errorMessage", errorMessage);
    stepResult.put("request", Map.of());
    stepResult.put("response", Map.of());
    stepResult.put("assertions", List.of());
    stepResult.put("extractedVariables", Map.of());
    stepResult.put("scriptResults", Map.of());
    stepResult.put("extra", Map.of("sortOrder", 1));

    Map<String, Object> reportData = new LinkedHashMap<>();
    reportData.put("request", Map.of());
    reportData.put("response", Map.of());
    reportData.put("assertions", List.of());
    reportData.put("extractedVariables", Map.of());
    reportData.put("scriptResults", Map.of());
    reportData.put("stepResults", List.of(stepResult));
    reportData.put("itemSnapshots", List.of());

    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("totalSteps", 1);
    summary.put("passedSteps", 0);
    summary.put("failedSteps", 1);
    summary.put("skippedSteps", 0);
    summary.put("errorMessage", errorMessage);
    summary.put("forcedByPlatform", true);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("summary", summary);
    result.put("durationMs", forcedDurationMs(task, now));
    result.put("errorMessage", errorMessage);
    result.put("reportData", reportData);
    return result;
}

long forcedDurationMs(LocalRunnerTaskEntity task, LocalDateTime now) {
    LocalDateTime startedAt = task.getStartedAt();
    if (startedAt == null) {
        startedAt = task.getAssignedAt();
    }
    if (startedAt == null) {
        startedAt = task.getCreatedAt();
    }
    return startedAt == null ? 0L : Math.max(0L, Duration.between(startedAt, now).toMillis());
}

    private String blankToDefault(String value, String fallback) {
        String normalized = blankToNull(value);
        return normalized == null ? fallback : normalized;
    }

    private String blankToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeStatus(String status, String fallback) {
        return blankToDefault(status, fallback).toUpperCase();
    }

    private int defaultResourceCost(Integer value) {
        return value == null || value <= 0 ? 1 : value;
    }

    private boolean isTaskAllowedForCapabilities(String taskTypeValue, List<String> capabilities) {
        if (taskTypeValue == null || taskTypeValue.isBlank()) {
            return true;
        }
        return capabilities == null || capabilities.isEmpty() || capabilities.stream().anyMatch(capability -> capability != null && capability.equalsIgnoreCase(taskTypeValue));
    }

    private int resolveAvailableSlots(Map<String, Object> resource) {
        int maxSlots = intFromMap(resource, "maxSlots", 1);
        int usedSlots = intFromMap(resource, "usedSlots", 0);
        int explicitAvailable = intFromMap(resource, "availableSlots", maxSlots - usedSlots);
        return Math.max(0, explicitAvailable);
    }

    private int intFromMap(Map<String, Object> values, String key, int fallback) {
        if (values == null || !values.containsKey(key)) {
            return fallback;
        }
        Object value = values.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private Map<String, Object> readMap(String json) {
        String normalized = blankToNull(json);
        if (normalized == null) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(normalized, new TypeReference<Map<String, Object>>() {
            });
        } catch (JsonProcessingException exception) {
            return Map.of();
        }
    }

    private List<String> readStringList(String json) {
        String normalized = blankToNull(json);
        if (normalized == null) {
            return List.of();
        }
        try {
            return objectMapper.readValue(normalized, new TypeReference<List<String>>() {
            });
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }

    private List<Map<String, Object>> readListMap(String json) {
        String normalized = blankToNull(json);
        if (normalized == null) {
            return List.of();
        }
        try {
            return objectMapper.readValue(normalized, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }
}
