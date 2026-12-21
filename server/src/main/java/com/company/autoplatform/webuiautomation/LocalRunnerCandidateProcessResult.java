package com.company.autoplatform.webuiautomation;

import com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectCandidate;
import com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterDetail;
import com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterSummary;

import java.util.List;

record LocalRunnerCandidateProcessResult(
            List<WebUiElementCollectCandidate> candidates,
            WebUiElementCollectFilterSummary filterSummary,
            List<WebUiElementCollectFilterDetail> filterDetails
    ) {
    }
