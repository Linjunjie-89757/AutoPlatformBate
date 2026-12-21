package com.company.autoplatform.webuiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.common.BadRequestException;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.defaultList;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.*;

/**
 * CI batch helpers (token validation, summary text, batch completion) for {@link WebUiExecutionDomainService}.
 */
@Component
public class WebUiCiBatchSupport {

    private static final String SUCCESS = "SUCCESS";
    private static final String FAILED = "FAILED";
    private static final String BEARER_PREFIX = "Bearer ";

    private final WebUiCiTokenMapper ciTokenMapper;
    private final WebUiRunBatchMapper runBatchMapper;
    private final WebUiExecutionNotificationPublisher notificationPublisher;

    public WebUiCiBatchSupport(
            WebUiCiTokenMapper ciTokenMapper,
            WebUiRunBatchMapper runBatchMapper,
            WebUiExecutionNotificationPublisher notificationPublisher
    ) {
        this.ciTokenMapper = ciTokenMapper;
        this.runBatchMapper = runBatchMapper;
        this.notificationPublisher = notificationPublisher;
    }

List<Long> normalizeBatchCaseIds(List<Long> caseIds) {
    if (caseIds == null || caseIds.isEmpty()) {
        throw new BadRequestException("Web UI batch run requires at least one case");
    }
    List<Long> normalized = caseIds.stream()
            .filter(id -> id != null)
            .distinct()
            .toList();
    if (normalized.isEmpty()) {
        throw new BadRequestException("Web UI batch run requires at least one case");
    }
    return normalized;
}

WebUiCiTokenEntity requireCiToken(String authorization) {
    String rawToken = extractBearerToken(authorization);
    WebUiCiTokenEntity token = ciTokenMapper.selectOne(new LambdaQueryWrapper<WebUiCiTokenEntity>()
            .eq(WebUiCiTokenEntity::getTokenHash, sha256(rawToken))
            .eq(WebUiCiTokenEntity::getStatus, 1));
    if (token == null) {
        throw new BadRequestException("Invalid Web UI CI token");
    }
    return token;
}

String extractBearerToken(String authorization) {
    String trimmed = blankToNull(authorization);
    if (trimmed == null || !trimmed.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
        throw new BadRequestException("Web UI CI trigger requires Bearer token");
    }
    String token = blankToNull(trimmed.substring(BEARER_PREFIX.length()));
    if (token == null) {
        throw new BadRequestException("Web UI CI trigger requires Bearer token");
    }
    return token;
}

String sha256(String value) {
    try {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
        throw new IllegalStateException("SHA-256 is not available", exception);
    }
}

String buildCiSummaryText(WebUiBatchRunResponse response) {
    if (SUCCESS.equals(response.status())) {
        return "Web UI 批次通过：" + response.successCases() + "/" + response.totalCases() + " 通过";
    }
    String summary = "Web UI 批次失败：" + response.failedCases() + "/" + response.totalCases() + " 失败";
    String firstFailure = blankToNull(response.failureSummary());
    return firstFailure == null ? summary : summary + "，首个失败：" + firstFailure;
}

List<WebUiCiFailedRunSummary> buildCiFailedRuns(List<WebUiRunSummary> runs) {
    return defaultList(runs).stream()
            .filter(run -> FAILED.equals(run.status()))
            .map(run -> new WebUiCiFailedRunSummary(
                    run.id(),
                    run.caseId(),
                    run.caseName(),
                    run.status(),
                    run.failureSummary(),
                    "/automation/web?tab=runs&runId=" + run.id()
            ))
            .toList();
}

WebUiRunBatchEntity finishBatch(WebUiRunBatchEntity batch, List<WebUiRunSummary> runs) {
    LocalDateTime finishedAt = LocalDateTime.now();
    int successCases = (int) runs.stream().filter(run -> SUCCESS.equals(run.status())).count();
    int failedCases = (int) runs.stream().filter(run -> FAILED.equals(run.status())).count();
    String status = failedCases > 0 ? FAILED : SUCCESS;
    String failureSummary = runs.stream()
            .filter(run -> FAILED.equals(run.status()))
            .map(WebUiRunSummary::failureSummary)
            .filter(summary -> summary != null && !summary.isBlank())
            .findFirst()
            .orElse(null);
    batch.setStatus(status);
    batch.setSuccessCases(successCases);
    batch.setFailedCases(failedCases);
    batch.setDurationMs(Math.max(0L, Duration.between(batch.getStartedAt(), finishedAt).toMillis()));
    batch.setFailureSummary(failureSummary);
    batch.setFinishedAt(finishedAt);
    batch.setUpdatedAt(finishedAt);
    runBatchMapper.updateById(batch);
    notificationPublisher.publishBatch(batch);
    return batch;
}
}
