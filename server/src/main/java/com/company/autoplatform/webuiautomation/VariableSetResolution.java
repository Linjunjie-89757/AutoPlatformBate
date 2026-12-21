package com.company.autoplatform.webuiautomation;

import java.util.List;

record VariableSetResolution(
        Long id,
        String name,
        List<WebUiExecutionContextSupport.VariableItem> variables
) {
}
