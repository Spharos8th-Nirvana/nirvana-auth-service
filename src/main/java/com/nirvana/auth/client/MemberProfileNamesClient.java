package com.nirvana.auth.client;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.MemberProfileNames;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class MemberProfileNamesClient implements MemberProfileNames {

    private final RestClient client;
    private final LoadBalancerClient loadBalancer;
    private final String baseUrl;

    MemberProfileNamesClient(@Value("${auth.member.base-url:}") String baseUrl, LoadBalancerClient loadBalancer) {
        this.baseUrl = baseUrl.strip().replaceFirst("/+$", "");
        this.loadBalancer = loadBalancer;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public Map<UUID, String> findNames(List<UUID> userUuids) {
        try {
            var response = client.post().uri(memberBaseUrl() + "/internal/profiles/lookup")
                    .body(new LookupRequest(userUuids)).retrieve()
                    .body(new ParameterizedTypeReference<ApiResponse<List<ProfileName>>>() {});
            if (response == null || !response.success() || response.data() == null) {
                throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
            }
            Map<UUID, String> names = new HashMap<>();
            for (var profile : response.data()) {
                names.put(profile.userUuid(), profile.name());
            }
            return names;
        } catch (RestClientException exception) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, exception);
        }
    }

    private String memberBaseUrl() {
        if (!baseUrl.isEmpty()) {
            return baseUrl;
        }
        var instance = loadBalancer.choose("member-service");
        if (instance == null) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        return instance.getUri().toString();
    }

    private record LookupRequest(List<UUID> userUuids) {
    }

    private record ProfileName(UUID userUuid, String name) {
    }
}
