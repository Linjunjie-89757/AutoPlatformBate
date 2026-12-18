package com.company.autoplatform.common;

import com.company.autoplatform.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class MissingResourceIntegrationTests extends IntegrationTestSupport {

    @Autowired
    private MockMvc mvc;

    @Test
    void authenticatedUnknownPathReturns404() throws Exception {
        mvc.perform(get("/api/missing-resource-check")
                        .with(authentication(SecurityContextHolder.getContext().getAuthentication())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("请求的资源不存在"));
    }

    @Test
    void publicUnknownPathReturns404() throws Exception {
        mvc.perform(get("/api/public/local-runner/missing-resource-check/unknown").with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("请求的资源不存在"));
    }

    @Test
    void protectedUnknownPathStillRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/missing-resource-check").with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }
}
