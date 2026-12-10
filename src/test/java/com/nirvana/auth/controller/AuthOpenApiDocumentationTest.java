package com.nirvana.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AuthOpenApiDocumentationTest extends ApiDocumentationTestSupport {

    private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch", "delete");

    @Test
    void documentsAccessAndPurposeForEveryAuthOperation() throws Exception {
        var response = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.accessToken.scheme").value("bearer"))
                .andExpect(jsonPath("$.security").doesNotExist())
                .andReturn().getResponse();
        JsonNode paths = JsonMapper.builder().build().readTree(response.getContentAsByteArray()).path("paths");

        assertThat(paths.properties()).isNotEmpty();
        for (var path : paths.properties()) {
            for (var operation : path.getValue().properties()) {
                if (HTTP_METHODS.contains(operation.getKey())) {
                    assertOperation(path.getKey(), operation.getKey(), operation.getValue());
                }
            }
        }
    }

    @Test
    void documentsSocialRedirectAndCallbackResponses() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/auth/social/{provider}/authorize'].get.responses['302'].headers.Location").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/social/{provider}/callback'].post.responses['200']"
                        + ".content['application/json'].examples['신규 가입']").exists());
    }

    private static void assertOperation(String path, String method, JsonNode operation) {
        String endpoint = method + " " + path;
        assertThat(operation.path("summary").asString()).as(endpoint).isNotBlank();
        String description = operation.path("description").asString();
        assertThat(description).as(endpoint).contains("접근 권한");
        if (path.equals("/api/v1/admin/admin-accounts")) {
            assertThat(description).as(endpoint).contains("ADMIN");
            assertThat(operation.path("security").get(0).has("accessToken")).as(endpoint).isTrue();
        } else if (path.startsWith("/api/v1/auth/me")) {
            assertThat(description).as(endpoint).contains("USER");
            assertThat(operation.path("security").get(0).has("accessToken")).as(endpoint).isTrue();
        } else if (path.startsWith("/api/v1/auth/operators/me")
                || path.startsWith("/api/v1/auth/operators/staff/")) {
            assertThat(description).as(endpoint).contains("OPERATOR");
            assertThat(operation.path("security").get(0).has("accessToken")).as(endpoint).isTrue();
        } else if (path.equals("/api/v1/admin/members") || path.startsWith("/api/v1/admin/members/")) {
            assertThat(description).as(endpoint).contains("ADMIN");
            assertThat(operation.path("security").get(0).has("accessToken")).as(endpoint).isTrue();
        } else {
            assertThat(description).as(endpoint).contains(path.startsWith("/internal/") ? "Member 내부 호출" : "공개");
            assertThat(operation.has("security")).as(endpoint).isFalse();
        }
    }
}
