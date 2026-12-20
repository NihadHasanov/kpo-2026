package studying.market.gateway;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.*;

class GatewayControllerTest {
    @Test
    @DisplayName("Gateway передаёт метод, user_id, тело и ответ без бизнес-логики")
    void forwardsRequestTest() throws Exception {
        var seen = new AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/orders", exchange -> {
            try (exchange) {
                seen.set(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                        + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] response = "{\"status\":\"NEW\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(201, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            var gateway = new GatewayController(base, base);
            var request = new MockHttpServletRequest("POST", "/api/orders");
            request.setQueryString("user_id=student");
            request.setContentType("application/json");
            var response = gateway.route(request, "{\"amount\":1}".getBytes(StandardCharsets.UTF_8));
            assertEquals(201, response.getStatusCode().value());
            assertEquals("POST /api/orders?user_id=student {\"amount\":1}", seen.get());
            assertEquals("{\"status\":\"NEW\"}", new String((byte[]) response.getBody(), StandardCharsets.UTF_8));
        } finally { server.stop(0); }
    }

    @Test
    @DisplayName("Недоступный сервис возвращает 503")
    void unavailableTest() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int port = server.getAddress().getPort();
        server.start();
        server.stop(0);
        var gateway = new GatewayController("http://127.0.0.1:" + port, "http://127.0.0.1:" + port);
        var request = new MockHttpServletRequest("GET", "/api/accounts/balance");
        request.setQueryString("user_id=student");
        assertEquals(503, gateway.route(request, null).getStatusCode().value());
    }
}
