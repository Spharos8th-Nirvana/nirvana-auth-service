package com.nirvana.auth.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.OperatorMembershipGateway.Membership;
import com.nirvana.auth.support.TestInternalTokens;
import com.nirvana.internalauth.InternalAuthFilter;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;

class MemberOperatorMembershipClientTest {
    private final String operatorUuid = UUID.randomUUID().toString();
    private final String templeUuid = UUID.randomUUID().toString();
    private final AtomicReference<String> requestedPath = new AtomicReference<>();
    private final AtomicReference<String> requestToken = new AtomicReference<>();
    private final LoadBalancerClient loadBalancer = mock(LoadBalancerClient.class);
    private HttpServer server;
    private MemberOperatorMembershipClient client;
    private int status;
    private String body;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                requestedPath.set(exchange.getRequestURI().getPath());
                requestToken.set(exchange.getRequestHeaders().getFirst(InternalAuthFilter.INTERNAL_TOKEN));
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        client = new MemberOperatorMembershipClient("http://127.0.0.1:" + server.getAddress().getPort(),
                TestInternalTokens.SECRET, loadBalancer);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void readsMembership() {
        respond(200, """
                {"success":true,"data":{"operatorUuid":"%s","templeUuid":"%s","role":"OWNER"},"error":null}
                """.formatted(operatorUuid, templeUuid));

        assertThat(client.find(operatorUuid)).contains(new Membership(operatorUuid, templeUuid, "OWNER"));
        assertThat(requestedPath.get()).isEqualTo("/internal/operators/" + operatorUuid + "/membership");
        assertThat(requestToken.get()).isEqualTo(TestInternalTokens.SECRET);
        verifyNoInteractions(loadBalancer);
    }

    @Test
    void treatsMembershipNotFoundAsNoMembership() {
        respond(404, """
                {"success":false,"data":null,"error":{"code":"MEMBERSHIP_NOT_FOUND","message":"x","traceId":"t"}}
                """);

        assertThat(client.find(operatorUuid)).isEmpty();
    }

    @Test
    void treatsOtherFailuresAsUnavailable() {
        respond(404, """
                {"success":false,"data":null,"error":{"code":"NOT_FOUND","message":"x","traceId":"t"}}
                """);
        assertUnavailable(client);

        respond(500, "{}");
        assertUnavailable(client);
    }

    @Test
    void discoversMemberWithoutExplicitAddress() {
        when(loadBalancer.choose("member-service")).thenReturn(new DefaultServiceInstance(
                "member-1", "member-service", "127.0.0.1", server.getAddress().getPort(), false));
        respond(200, """
                {"success":true,"data":{"operatorUuid":"%s","templeUuid":"%s","role":"OWNER"},"error":null}
                """.formatted(operatorUuid, templeUuid));

        var discovered = new MemberOperatorMembershipClient("", TestInternalTokens.SECRET, loadBalancer);
        assertThat(discovered.find(operatorUuid)).contains(new Membership(operatorUuid, templeUuid, "OWNER"));
        assertThat(requestToken.get()).isEqualTo(TestInternalTokens.SECRET);
    }

    @Test
    void isUnavailableWithoutMemberInstance() {
        assertUnavailable(new MemberOperatorMembershipClient("", TestInternalTokens.SECRET, loadBalancer));
    }

    private void respond(int status, String body) {
        this.status = status;
        this.body = body;
    }

    private void assertUnavailable(MemberOperatorMembershipClient target) {
        assertThatThrownBy(() -> target.find(operatorUuid)).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
    }
}
