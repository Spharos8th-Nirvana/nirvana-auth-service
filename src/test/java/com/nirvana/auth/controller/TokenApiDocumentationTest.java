package com.nirvana.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nirvana.auth.dto.token.TokenPair;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import org.junit.jupiter.api.Test;

class TokenApiDocumentationTest extends ApiDocumentationTestSupport {
    private static final String REFRESH = "/api/v1/auth/token/refresh";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String OLD_TOKEN = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549.exampleOldRefreshTokenValueExampleOldRefre";
    private static final String NEW_TOKEN = "5d6acd75-b9bd-4dbc-850a-247fc5c0b549.exampleNewRefreshTokenValueExampleNewRefre";
    private static final String BODY = "{\"refreshToken\":\"" + OLD_TOKEN + "\"}";

    @Test
    void documentsSuccessfulRefresh() throws Exception {
        when(sessions.refresh(OLD_TOKEN)).thenReturn(new TokenPair("example.access.token", NEW_TOKEN, 900));

        submit(REFRESH, BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("example.access.token"))
                .andExpect(jsonPath("$.data.refreshToken").value(NEW_TOKEN))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andDo(document("auth/token-refresh/succeeded"));
    }

    @Test
    void documentsMissingRefreshToken() throws Exception {
        expectError(submit(REFRESH, "{}"), 400, "VALIDATION_FAILED")
                .andExpect(jsonPath("$.error.details[0].field").value("refreshToken"))
                .andExpect(jsonPath("$.error.details[0].reason").value("필수 입력 항목입니다."))
                .andDo(document("auth/token-refresh/validation-failed"));
    }

    @Test
    void documentsRejectedRefreshToken() throws Exception {
        when(sessions.refresh(OLD_TOKEN)).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        expectError(submit(REFRESH, BODY), 401, "UNAUTHORIZED")
                .andDo(document("auth/token-refresh/unauthorized"));
    }

    @Test
    void documentsRefreshStorageUnavailable() throws Exception {
        when(sessions.refresh(OLD_TOKEN)).thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE));

        expectError(submit(REFRESH, BODY), 503, "SERVICE_UNAVAILABLE")
                .andDo(document("auth/token-refresh/service-unavailable"));
    }

    @Test
    void documentsLogout() throws Exception {
        submit(LOGOUT, BODY).andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andDo(document("auth/logout/no-content"));
        verify(sessions).logout(OLD_TOKEN);
    }

    @Test
    void logoutWithoutTokenOrBodyStillSucceeds() throws Exception {
        submit(LOGOUT, "{}").andExpect(status().isNoContent());
        mvc.perform(post(LOGOUT)).andExpect(status().isNoContent());
        verify(sessions, never()).logout(anyString());
    }

    @Test
    void documentsLogoutStorageUnavailable() throws Exception {
        doThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE)).when(sessions).logout(any());

        expectError(submit(LOGOUT, BODY), 503, "SERVICE_UNAVAILABLE")
                .andDo(document("auth/logout/service-unavailable"));
    }

    @Test
    void exposesTokenInterfaceDocumentation() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['" + REFRESH + "'].post.responses['200'].content['application/json']").exists())
                .andExpect(jsonPath("$.paths['" + REFRESH + "'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['" + LOGOUT + "'].post.responses['204'].content").doesNotExist());
    }
}
