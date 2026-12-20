package studying.market.gateway;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/** Routes public HTTP requests without storage, payment logic or orchestration. */
@RestController
public class GatewayController {
    private static final Logger LOG = LoggerFactory.getLogger(GatewayController.class);
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final String ordersUrl;
    private final String paymentsUrl;

    public GatewayController(@Value("${app.orders-url}") String ordersUrl,
                             @Value("${app.payments-url}") String paymentsUrl) {
        this.ordersUrl = ordersUrl;
        this.paymentsUrl = paymentsUrl;
    }

    /** Forwards method, path, query and JSON, preserving downstream status and body. */
    @RequestMapping(path = {"/api/orders", "/api/orders/**", "/api/accounts", "/api/accounts/**"},
                    method = {RequestMethod.GET, RequestMethod.POST})
    public ResponseEntity<?> route(HttpServletRequest request, @RequestBody(required = false) byte[] body) {
        String path = request.getRequestURI();
        String base = path.startsWith("/api/orders") ? ordersUrl : paymentsUrl;
        String query = request.getQueryString();
        try {
            var target = URI.create(base + path + (query == null ? "" : "?" + query));
            var builder = HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(10))
                    .method(request.getMethod(), body == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofByteArray(body));
            String contentType = request.getContentType();
            if (contentType != null) { builder.header("Content-Type", contentType); }
            var response = client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            var headers = new HttpHeaders();
            response.headers().firstValue("Content-Type").ifPresent(v -> headers.set("Content-Type", v));
            response.headers().firstValue("Location").ifPresent(v -> headers.set("Location", v));
            return ResponseEntity.status(response.statusCode()).headers(headers).body(response.body());
        } catch (HttpTimeoutException error) {
            return failure(504, "UPSTREAM_TIMEOUT", "Service did not respond in time");
        } catch (IOException error) {
            LOG.warn("Downstream service is unavailable: {}", base, error);
            return failure(503, "UPSTREAM_UNAVAILABLE", "Service unavailable");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return failure(503, "UPSTREAM_INTERRUPTED", "Request interrupted");
        } catch (IllegalArgumentException error) {
            return failure(400, "INVALID_REQUEST", "Invalid request URI");
        }
    }

    private ResponseEntity<Map<String, String>> failure(int status, String code, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("code", code, "message", message));
    }
}
