package com.nirvana.auth.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientResponseException;

class WithdrawalCompletionClientTest {
    private final String uuid = UUID.randomUUID().toString();
    private HttpServer server;
    private WithdrawalCompletionClient client;
    private String bookingBody = """
            {"success":true,"data":{"eligible":true}}
            """;
    private String memberErrorCode = "PROFILE_NOT_FOUND";

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/eligibility/" + uuid, exchange -> {
            try (exchange) {
                respond(exchange, "GET", 200, bookingBody);
            }
        });
        server.createContext("/internal/profiles/" + uuid, exchange -> {
            try (exchange) {
                respond(exchange, "DELETE", 404, """
                        {"success":false,"data":null,"error":{"code":"%s"}}
                        """.formatted(memberErrorCode));
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        client = new WithdrawalCompletionClient(base + "/internal/eligibility/{userUuid}", base,
                com.nirvana.auth.support.TestInternalTokens.SECRET);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void requiresExplicitBookingEligibility() {
        assertThat(client.isEligible(uuid)).isTrue();
        bookingBody = """
                {"success":true,"data":{}}
                """;
        assertThat(client.isEligible(uuid)).isFalse();
    }

    @Test
    void acceptsOnlyDocumentedMemberNotFoundAsComplete() {
        client.anonymizeProfile(uuid);
        memberErrorCode = "NOT_FOUND";
        assertThatThrownBy(() -> client.anonymizeProfile(uuid)).isInstanceOf(RestClientResponseException.class);
    }

    private static void respond(HttpExchange exchange, String method, int status, String body) throws IOException {
        if (!method.equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(405, -1);
            return;
        }
        byte[] payload = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, payload.length);
        exchange.getResponseBody().write(payload);
    }
}
