package com.company.autoplatform.webuiautomation;

import java.util.Map;

record RunProfile(
        Long environmentId,
        String environmentName,
        String browserType,
        boolean headless,
        String baseUrl,
        int defaultTimeoutMs,
        Long variableSetId,
        String variableSetName,
        Map<String, WebUiExecutionContextSupport.RuntimeVariable> variables,
        String mockExecutionToken,
        String contextSnapshotJson
) {
}
