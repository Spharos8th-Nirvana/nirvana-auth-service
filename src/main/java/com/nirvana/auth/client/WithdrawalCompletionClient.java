package com.nirvana.auth.client;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.service.WithdrawalCompletionGateway;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * 탈퇴 완료 처리 중 Booking 탈퇴 가능 여부 조회와 Member 프로필 익명화를 호출한다.
 * 서비스 간 /internal/** 호출이라 인증 헤더를 붙이지 않는다(결정 34).
 */
@Component
@ConditionalOnProperty(prefix = "auth.withdrawal-completion", name = "enabled", havingValue = "true")
class WithdrawalCompletionClient implements WithdrawalCompletionGateway {
    private final RestClient client;
    private final String bookingUrl;
    private final String memberUrl;

    WithdrawalCompletionClient(@Value("${auth.withdrawal-completion.booking-url}") String bookingUrl,
                               @Value("${auth.withdrawal-completion.member-base-url}") String memberBaseUrl) {
        if (!bookingUrl.contains("{userUuid}") || !isHttpUrl(bookingUrl.replace("{userUuid}", "test"))
                || !isHttpUrl(memberBaseUrl)) {
            throw new IllegalArgumentException("Withdrawal completion requires absolute Booking and Member URLs");
        }
        this.bookingUrl = bookingUrl;
        this.memberUrl = memberBaseUrl.replaceFirst("/+$", "") + "/internal/profiles/{userUuid}";
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isEligible(String uuid) {
        var response = client.get().uri(bookingUrl, uuid).retrieve()
                .body(new ParameterizedTypeReference<ApiResponse<Eligibility>>() {});
        return response != null && response.success() && response.data() != null
                && Boolean.TRUE.equals(response.data().eligible());
    }

    @Override
    public void anonymizeProfile(String uuid) {
        try {
            var response = client.delete().uri(memberUrl, uuid).retrieve().toBodilessEntity();
            if (response.getStatusCode() != HttpStatus.NO_CONTENT) {
                throw new IllegalStateException("Unexpected Member anonymization response status");
            }
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode() != HttpStatus.NOT_FOUND) {
                throw exception;
            }
            var response = exception.getResponseBodyAs(ApiResponse.class);
            if (response == null || response.error() == null || !"PROFILE_NOT_FOUND".equals(response.error().code())) {
                throw exception;
            }
        }
    }

    private static boolean isHttpUrl(String url) {
        URI uri = URI.create(url);
        return uri.getHost() != null && ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()));
    }

    private record Eligibility(Boolean eligible) {
    }
}
