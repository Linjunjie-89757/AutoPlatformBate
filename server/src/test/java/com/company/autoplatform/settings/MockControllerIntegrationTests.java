package com.company.autoplatform.settings;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.company.autoplatform.IntegrationTestSupport;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceMapper;
import com.company.autoplatform.workspace.WorkspaceScope;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@TestPropertySource(properties = "autoplatform.mock.require-execution-token=true")
class MockControllerIntegrationTests extends IntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WorkspaceMapper workspaceMapper;

    @Autowired
    private MockApplicationMapper applicationMapper;

    @Autowired
    private MockCallLogMapper callLogMapper;

    @Autowired
    private MockDomainService mockDomainService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unmatchedCallLogCountOnlyIncludesRecentUnmatchedLogsForApplication() throws Exception {
        WorkspaceEntity workspace = workspaceMapper.selectOne(Wrappers.<WorkspaceEntity>lambdaQuery()
                .eq(WorkspaceEntity::getWorkspaceCode, WORKSPACE_CODE));
        org.junit.jupiter.api.Assertions.assertNotNull(workspace);

        String suffix = UUID.randomUUID().toString().replace("-", "");
        MockApplicationEntity target = createApplication(workspace.getId(), "target-" + suffix);
        MockApplicationEntity other = createApplication(workspace.getId(), "other-" + suffix);
        LocalDateTime now = LocalDateTime.now();

        insertCallLog(workspace.getId(), target.getId(), 0, now.minusMinutes(5));
        insertCallLog(workspace.getId(), target.getId(), 1, now.minusMinutes(5));
        insertCallLog(workspace.getId(), target.getId(), 0, now.minusHours(25));
        insertCallLog(workspace.getId(), other.getId(), 0, now.minusMinutes(5));

        mockMvc.perform(get("/api/settings/mock/call-logs/unmatched-count")
                        .header(WorkspaceScope.HEADER, WORKSPACE_CODE)
                        .param("appId", target.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", is(1)));
    }

    @Test
    void requiresTokenForUnpublishedMockAndRedactsCredentialsFromCallLog() throws Exception {
        WorkspaceEntity workspace = workspaceMapper.selectOne(Wrappers.<WorkspaceEntity>lambdaQuery()
                .eq(WorkspaceEntity::getWorkspaceCode, WORKSPACE_CODE));
        String appCode = "draft-" + UUID.randomUUID().toString().replace("-", "");
        MockApplicationEntity application = createApplication(workspace.getId(), appCode);

        mockMvc.perform(get("/api/mock/{appCode}/draft", appCode)
                        .with(anonymous()))
                .andExpect(status().isUnauthorized());

        MockCallLogEntity log = callLogMapper.selectOne(Wrappers.<MockCallLogEntity>lambdaQuery()
                .eq(MockCallLogEntity::getAppId, application.getId())
                .orderByDesc(MockCallLogEntity::getId)
                .last("LIMIT 1"));
        org.junit.jupiter.api.Assertions.assertNotNull(log);
        org.junit.jupiter.api.Assertions.assertEquals("EXECUTION_TOKEN_REQUIRED", log.getStatus());

        mockMvc.perform(get("/api/mock/{appCode}/draft", appCode)
                        .with(anonymous())
                        .header(MockExecutionCredentialService.HEADER, "private-invalid-token")
                        .header("Authorization", "Bearer private-authorization-token")
                        .header("Cookie", "session=private-cookie"))
                .andExpect(status().isUnauthorized());

        MockCallLogEntity rejectedCall = callLogMapper.selectOne(Wrappers.<MockCallLogEntity>lambdaQuery()
                .eq(MockCallLogEntity::getAppId, application.getId())
                .orderByDesc(MockCallLogEntity::getId)
                .last("LIMIT 1"));
        org.junit.jupiter.api.Assertions.assertNotNull(rejectedCall);
        org.junit.jupiter.api.Assertions.assertFalse(rejectedCall.getRequestHeadersJson().contains("private-invalid-token"));
        org.junit.jupiter.api.Assertions.assertFalse(rejectedCall.getRequestHeadersJson().contains("private-authorization-token"));
        org.junit.jupiter.api.Assertions.assertFalse(rejectedCall.getRequestHeadersJson().contains("private-cookie"));
        org.junit.jupiter.api.Assertions.assertTrue(rejectedCall.getRequestHeadersJson().contains("[REDACTED]"));
    }

    @Test
    void authorizedTokensSupportDraftAndPublishedMockAndCannotBeUsedForAnotherApplication() throws Exception {
        WorkspaceEntity workspace = workspaceMapper.selectOne(Wrappers.<WorkspaceEntity>lambdaQuery()
                .eq(WorkspaceEntity::getWorkspaceCode, WORKSPACE_CODE));
        String appCode = "secure-" + UUID.randomUUID().toString().replace("-", "");
        MockApplicationEntity application = createApplication(workspace.getId(), appCode);
        MockModels.MockEndpointItem endpoint = mockDomainService.createEndpoint(WORKSPACE_CODE,
                new MockModels.MockEndpointRequest(WORKSPACE_CODE, application.getId(), "Draft endpoint", "GET",
                        "/draft", null, 1));
        mockDomainService.createScenario(WORKSPACE_CODE, new MockModels.MockScenarioRequest(
                WORKSPACE_CODE, application.getId(), endpoint.id(), "Default response", 1, "{}", 200,
                "{}", "{\"message\":\"draft-ok\"}", 0, "{}", 1));

        mockMvc.perform(post("/api/settings/mock/applications/{id}/execution-token", application.getId())
                        .with(anonymous()).header(WorkspaceScope.HEADER, WORKSPACE_CODE))
                .andExpect(status().isUnauthorized());
        String tokenResponse = mockMvc.perform(post("/api/settings/mock/applications/{id}/execution-token", application.getId())
                        .header(WorkspaceScope.HEADER, WORKSPACE_CODE))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String draftToken = objectMapper.readTree(tokenResponse).path("data").path("token").asText();

        mockMvc.perform(get("/api/mock/{appCode}/draft", appCode).with(anonymous())
                        .header(MockExecutionCredentialService.HEADER, draftToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("draft-ok"));

        String otherAppCode = appCode + "-other";
        createApplication(workspace.getId(), otherAppCode);
        mockMvc.perform(get("/api/mock/{appCode}/draft", otherAppCode).with(anonymous())
                        .header(MockExecutionCredentialService.HEADER, draftToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/mock/{appCode}/draft", appCode).with(anonymous())
                        .header(WorkspaceScope.HEADER, "another-workspace")
                        .header(MockExecutionCredentialService.HEADER, draftToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/settings/mock/applications/{id}/releases", application.getId())
                        .header(WorkspaceScope.HEADER, WORKSPACE_CODE))
                .andExpect(status().isOk());
        String publishedTokenResponse = mockMvc.perform(post("/api/settings/mock/applications/{id}/execution-token", application.getId())
                        .header(WorkspaceScope.HEADER, WORKSPACE_CODE))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String publishedToken = objectMapper.readTree(publishedTokenResponse).path("data").path("token").asText();
        mockMvc.perform(get("/api/mock/{appCode}/draft", appCode).with(anonymous())
                        .header(MockExecutionCredentialService.HEADER, publishedToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("draft-ok"));
        mockMvc.perform(get("/api/mock/{appCode}/draft", appCode).with(anonymous()))
                .andExpect(status().isUnauthorized());
    }

    private MockApplicationEntity createApplication(Long workspaceId, String appCode) {
        MockApplicationEntity application = new MockApplicationEntity();
        application.setWorkspaceId(workspaceId);
        application.setAppName(appCode);
        application.setAppCode(appCode);
        application.setStatus(1);
        application.setCreatedAt(LocalDateTime.now());
        application.setUpdatedAt(LocalDateTime.now());
        applicationMapper.insert(application);
        return application;
    }

    private void insertCallLog(Long workspaceId, Long appId, int matched, LocalDateTime createdAt) {
        MockCallLogEntity log = new MockCallLogEntity();
        log.setWorkspaceId(workspaceId);
        log.setAppId(appId);
        log.setHttpMethod("GET");
        log.setRequestPath("/health");
        log.setResponseStatus(200);
        log.setMatched(matched);
        log.setStatus(matched == 1 ? "MATCHED" : "NOT_MATCHED");
        log.setCreatedAt(createdAt);
        log.setUpdatedAt(createdAt);
        callLogMapper.insert(log);
    }
}
