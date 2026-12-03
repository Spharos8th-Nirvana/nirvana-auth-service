package com.nirvana.auth.client;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.OwnerReviewGateway;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class TempleOwnerReviewClient implements OwnerReviewGateway {
    private final RestClient client;
    private final URI endpoint;
    private final String serviceToken;

    TempleOwnerReviewClient(@Value("${auth.owner-review.url:}") String url,
                            @Value("${auth.owner-review.service-token:}") String serviceToken) {
        this.endpoint = url.isBlank() ? null : URI.create(url);
        this.serviceToken = serviceToken;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isConfigured() {
        return endpoint != null && !serviceToken.isBlank();
    }

    @Override
    public UUID submit(Submission submission) {
        try {
            var response = client.post().uri(endpoint)
                    .header("X-Temple-Service-Token", serviceToken)
                    .header("Idempotency-Key", submission.operatorUuid())
                    .body(submission)
                    .retrieve().body(new ParameterizedTypeReference<ApiResponse<ReviewResponse>>() {});
            if (response == null || !response.success() || response.data() == null
                    || response.data().approvalRequestUuid() == null) {
                throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
            }
            return response.data().approvalRequestUuid();
        } catch (RestClientException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }

    private record ReviewResponse(UUID approvalRequestUuid) {
    }
}
