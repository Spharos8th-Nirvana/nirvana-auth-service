package com.nirvana.auth.client;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.OwnerReviewGateway;
import java.time.Duration;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Temple POST /internal/v1/operator-reviews로 운영자 가입의 사업자 심사를 접수한다(AUTH-61).
 * 서비스 간 호출이라 인증 헤더를 붙이지 않는다(결정 34). 주소가 비어 있으면 Eureka에서 program-temple-service를 찾는다.
 */
@Slf4j
@Component
class TempleOwnerReviewClient implements OwnerReviewGateway {
    private static final String TEMPLE_SERVICE_ID = "program-temple-service";
    private static final String REVIEW_PATH = "/internal/v1/operator-reviews";

    private final RestClient client;
    private final LoadBalancerClient loadBalancer;
    private final String baseUrl;

    TempleOwnerReviewClient(@Value("${auth.owner-review.base-url:}") String baseUrl,
                            LoadBalancerClient loadBalancer) {
        this.baseUrl = baseUrl.strip().replaceFirst("/+$", "");
        this.loadBalancer = loadBalancer;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public UUID submit(Submission submission) {
        try {
            var response = client.post().uri(templeBaseUrl() + REVIEW_PATH)
                    .header("Idempotency-Key", submission.operatorUuid())
                    .body(submission)
                    .retrieve().body(new ParameterizedTypeReference<ApiResponse<ReviewResponse>>() {});
            if (response == null || !response.success() || response.data() == null
                    || response.data().approvalRequestUuid() == null) {
                throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
            }
            return response.data().approvalRequestUuid();
        } catch (RestClientException exception) {
            log.warn("Temple owner review intake failed. step=OWNER_REVIEW_SUBMIT cause={}",
                    exception.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    private String templeBaseUrl() {
        if (!baseUrl.isEmpty()) {
            return baseUrl;
        }
        var instance = loadBalancer.choose(TEMPLE_SERVICE_ID);
        if (instance == null) {
            log.warn("Temple owner review intake unavailable: no instance for {}", TEMPLE_SERVICE_ID);
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        return instance.getUri().toString();
    }

    private record ReviewResponse(UUID approvalRequestUuid) {
    }
}
