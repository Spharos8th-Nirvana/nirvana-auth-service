package com.nirvana.auth.client;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.OperatorMembershipGateway;
import com.nirvana.internalauth.InternalAuthFilter;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Member GET /internal/operators/{operatorUuid}/membership. 공통 서비스 토큰으로 인증한다.
 * 404 MEMBERSHIP_NOT_FOUND만 소속 없음으로 보고, 그 밖의 실패는 SERVICE_UNAVAILABLE로 바꾼다.
 */
@Slf4j
@Component
class MemberOperatorMembershipClient implements OperatorMembershipGateway {
    private static final String MEMBERSHIP_NOT_FOUND = "MEMBERSHIP_NOT_FOUND";
    private static final String MEMBER_SERVICE_ID = "member-service";

    private final RestClient client;
    private final LoadBalancerClient loadBalancer;
    private final String baseUrl;

    MemberOperatorMembershipClient(@Value("${auth.member.base-url:}") String baseUrl,
                                   @Value("${INTERNAL_TOKEN_SECRET}") String internalTokenSecret,
                                   LoadBalancerClient loadBalancer) {
        this.baseUrl = baseUrl.strip().replaceFirst("/+$", "");
        this.loadBalancer = loadBalancer;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().requestFactory(factory)
                .defaultHeader(InternalAuthFilter.INTERNAL_TOKEN, internalTokenSecret).build();
    }

    @Override
    public Optional<Membership> find(String operatorUuid) {
        try {
            var response = client.get().uri(memberBaseUrl() + "/internal/operators/{operatorUuid}/membership",
                            operatorUuid)
                    .retrieve().body(new ParameterizedTypeReference<ApiResponse<MembershipResponse>>() {});
            if (response == null || !response.success() || response.data() == null
                    || response.data().templeUuid() == null || response.data().role() == null) {
                throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
            }
            var data = response.data();
            return Optional.of(new Membership(operatorUuid, data.templeUuid().toString(), data.role()));
        } catch (HttpClientErrorException.NotFound exception) {
            if (isMembershipNotFound(exception)) {
                return Optional.empty();
            }
            log.warn("Member membership lookup failed. step=MEMBERSHIP_LOOKUP status=404");
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        } catch (RestClientException exception) {
            log.warn("Member membership lookup failed. step=MEMBERSHIP_LOOKUP cause={}",
                    exception.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    private String memberBaseUrl() {
        if (!baseUrl.isEmpty()) {
            return baseUrl;
        }
        var instance = loadBalancer.choose(MEMBER_SERVICE_ID);
        if (instance == null) {
            log.warn("Member membership lookup unavailable: no instance for {}", MEMBER_SERVICE_ID);
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        return instance.getUri().toString();
    }

    private static boolean isMembershipNotFound(HttpClientErrorException exception) {
        try {
            var body = exception.getResponseBodyAs(new ParameterizedTypeReference<ApiResponse<Void>>() {});
            return body != null && body.error() != null && MEMBERSHIP_NOT_FOUND.equals(body.error().code());
        } catch (RuntimeException parseFailure) {
            return false;
        }
    }

    private record MembershipResponse(UUID operatorUuid, UUID templeUuid, String role) {
    }
}
