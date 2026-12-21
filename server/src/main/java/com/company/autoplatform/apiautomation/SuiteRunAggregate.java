package com.company.autoplatform.apiautomation;

import com.company.autoplatform.apiautomation.ApiAutomationModels.ApiRunStepResultResponse;
import com.company.autoplatform.apiautomation.ApiAutomationModels.ApiExecutionSuiteDataIteration;
import com.company.autoplatform.apiautomation.ApiAutomationModels.ApiExecutionSuiteRunItemSnapshot;

import java.util.List;

record SuiteRunAggregate(
        Long taskId,
        Long reportId,
        boolean success,
        String failureSummary,
        List<ApiRunStepResultResponse> stepResults,
        List<ApiExecutionSuiteRunItemSnapshot> itemSnapshots,
        List<ApiExecutionSuiteDataIteration> dataIterations
) {
}
