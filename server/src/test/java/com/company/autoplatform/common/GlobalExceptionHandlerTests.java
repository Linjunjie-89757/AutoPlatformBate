package com.company.autoplatform.common;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTests {

    @Test
    void mapsUploadSizeExceptionTo413WithSafeApiResponse() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new UploadController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(post("/test/upload"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.message").value("上传文件超过大小限制"));
    }

    @RestController
    static class UploadController {

        @PostMapping("/test/upload")
        void upload() {
            throw new MaxUploadSizeExceededException(1024);
        }
    }
}
