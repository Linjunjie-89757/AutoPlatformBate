package com.company.autoplatform.webuiautomation;

import com.company.autoplatform.settings.MockExecutionCredentialService;
import com.company.autoplatform.settings.MockReleaseEntity;

record MockResolution(
        Long id,
        String appName,
        String appCode,
        String baseUrl,
        MockReleaseEntity release,
        String workspaceCode
) {
    Long releaseId() {
        return release == null ? null : release.getId();
    }

    Integer releaseVersion() {
        return release == null ? null : release.getVersionNo();
    }

    String executionToken(MockExecutionCredentialService credentialService) {
        return release == null ? null : credentialService.issue(workspaceCode, appCode, release.getId());
    }
}
