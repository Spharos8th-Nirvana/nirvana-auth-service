package com.nirvana.auth.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.service.OwnerReviewGateway.Submission;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import tools.jackson.databind.json.JsonMapper;

class TempleOwnerReviewClientTest {
    private final UUID reviewUuid = UUID.randomUUID();
    private final Submission submission = new Submission(UUID.randomUUID().toString(),
            "BUSINESS", "1234567890", "테스트 사찰", "테스트대표", LocalDate.of(2020, 1, 1), UUID.randomUUID());
    private final AtomicReference<Request> received = new AtomicReference<>();
    private final LoadBalancerClient loadBalancer = mock(LoadBalancerClient.class);
    private HttpServer server;
    private TempleOwnerReviewClient client;
    private int responseStatus = 200;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                var headers = exchange.getRequestHeaders();
                received.set(new Request(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                        headers.getFirst("X-Temple-Service-Token"), headers.getFirst("Idempotency-Key"),
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                byte[] body = """
                        {"success":true,"data":{"approvalRequestUuid":"%s"},"error":null}
                        """.formatted(reviewUuid).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(responseStatus, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        client = new TempleOwnerReviewClient("http://127.0.0.1:" + server.getAddress().getPort() + "/", loadBalancer);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void submitsReviewToInternalPathWithoutServiceToken() {
        assertThat(client.submit(submission)).isEqualTo(reviewUuid);

        Request request = received.get();
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.path()).isEqualTo("/internal/v1/operator-reviews");
        assertThat(request.token()).isNull();
        assertThat(request.idempotencyKey()).isEqualTo(submission.operatorUuid());
        var body = JsonMapper.builder().build().readTree(request.body());
        assertThat(body.path("operatorUuid").stringValue()).isEqualTo(submission.operatorUuid());
        assertThat(body.path("registrationType").stringValue()).isEqualTo("BUSINESS");
        assertThat(body.path("openingDate").stringValue()).isEqualTo("2020-01-01");
        assertThat(body.path("certificateMediaUuid").stringValue()).isEqualTo(submission.certificateMediaUuid().toString());
        assertThat(body.has("password")).isFalse();
        assertThat(body.has("email")).isFalse();
        verifyNoInteractions(loadBalancer);
    }

    @Test
    void discoversTempleWithoutExplicitAddress() {
        when(loadBalancer.choose("program-temple-service")).thenReturn(new DefaultServiceInstance(
                "temple-1", "program-temple-service", "127.0.0.1", server.getAddress().getPort(), false));

        var discovered = new TempleOwnerReviewClient("", loadBalancer);

        assertThat(discovered.submit(submission)).isEqualTo(reviewUuid);
        assertThat(received.get().path()).isEqualTo("/internal/v1/operator-reviews");
    }

    @Test
    void isUnavailableWithoutTempleInstance() {
        assertUnavailable(new TempleOwnerReviewClient("", loadBalancer));
    }

    @Test
    void mapsTempleFailureToServiceUnavailable() {
        responseStatus = 503;
        assertUnavailable(client);
    }

    private void assertUnavailable(TempleOwnerReviewClient target) {
        assertThatThrownBy(() -> target.submit(submission)).isInstanceOfSatisfying(
                BusinessException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.SERVICE_UNAVAILABLE));
    }

    private record Request(String method, String path, String token, String idempotencyKey, String body) {
    }
}
