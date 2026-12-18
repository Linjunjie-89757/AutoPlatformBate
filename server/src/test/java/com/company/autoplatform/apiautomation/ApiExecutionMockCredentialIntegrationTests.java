package com.company.autoplatform.apiautomation;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.company.autoplatform.IntegrationTestSupport;
import com.company.autoplatform.settings.MockApplicationEntity;
import com.company.autoplatform.settings.MockApplicationMapper;
import com.company.autoplatform.settings.MockDomainService;
import com.company.autoplatform.settings.MockExecutionCredentialService;
import com.company.autoplatform.settings.MockModels;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@TestPropertySource(properties = "autoplatform.mock.require-execution-token=true")
class ApiExecutionMockCredentialIntegrationTests extends IntegrationTestSupport {

    @Autowired
    private ApiExecutionEngineSupport executionEngine;

    @Autowired
    private MockDomainService mockDomainService;

    @Autowired
    private MockApplicationMapper applicationMapper;

    @Autowired
    private WorkspaceMapper workspaceMapper;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void platformExecutionCanInvokeUnpublishedMockWhenCredentialsAreRequired() throws Exception {
        WorkspaceEntity workspace = workspaceMapper.selectOne(Wrappers.<WorkspaceEntity>lambdaQuery()
                .eq(WorkspaceEntity::getWorkspaceCode, WORKSPACE_CODE));
        MockApplicationEntity application = new MockApplicationEntity();
        application.setWorkspaceId(workspace.getId());
        application.setAppName("Execution engine draft");
        application.setAppCode("engine-" + UUID.randomUUID().toString().replace("-", ""));
        application.setStatus(1);
        application.setCreatedAt(LocalDateTime.now());
        application.setUpdatedAt(LocalDateTime.now());
        applicationMapper.insert(application);
        MockModels.MockEndpointItem endpoint = mockDomainService.createEndpoint(WORKSPACE_CODE,
                new MockModels.MockEndpointRequest(WORKSPACE_CODE, application.getId(), "Draft endpoint",
                        "GET", "/draft", null, 1));
        mockDomainService.createScenario(WORKSPACE_CODE, new MockModels.MockScenarioRequest(
                WORKSPACE_CODE, application.getId(), endpoint.id(), "Default response", 1, "{}", 200,
                "{}", "{\"message\":\"engine-draft-ok\"}", 0, "{}", 1));

        var context = executionEngine.buildExecutionContext(workspace.getId(), null, null, application.getId(), true);
        assertThat(context.environment().mockReleaseId()).isNull();
        assertThat(context.environment().mockExecutionToken()).isNotBlank();

        mockMvc.perform(get("/api/mock/{appCode}/draft", application.getAppCode())
                        .with(anonymous())
                        .header(MockExecutionCredentialService.HEADER, context.environment().mockExecutionToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("engine-draft-ok"));
    }
}
