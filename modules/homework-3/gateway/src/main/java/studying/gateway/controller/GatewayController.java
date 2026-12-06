package studying.gateway.controller;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

@RestController
@RequestMapping("/api/v1")
public class GatewayController {
    private final WebClient storageClient;
    private final WebClient analysisClient;

    public GatewayController(WebClient storageClient, WebClient analysisClient) {
        this.storageClient = storageClient;
        this.analysisClient = analysisClient;
    }

    @PostMapping("/submit")
    public ResponseEntity<?> submit(@RequestParam String studentName,
                                    @RequestParam String assignmentId,
                                    @RequestParam MultipartFile file) {
        try {
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("studentName", studentName);
            body.add("assignmentId", assignmentId);
            body.add("file", new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename();
                }
            });

            Map<?, ?> storageResponse = storageClient.post()
                    .uri("/api/storage/submissions")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(BodyInserters.fromMultipartData(body))
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(5))
                    .block();

            if (storageResponse == null) {
                throw new RuntimeException("Empty response from Storage Service");
            }

            Map<String, String> analysisRequest = Map.of(
                    "submissionId", storageResponse.get("id").toString(),
                    "assignmentId", assignmentId,
                    "filePath", storageResponse.get("filePath").toString()
            );

            Map<?, ?> analysisResponse = analysisClient.post()
                    .uri("/api/analysis/analyze")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(analysisRequest)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(5))
                    .block();

            return ResponseEntity.ok(analysisResponse);

        } catch (WebClientResponseException e) {
            return ResponseEntity.status(e.getStatusCode())
                    .body(Map.of("error", "Service error: " + e.getResponseBodyAsString()));
        } catch (WebClientRequestException e) {
            String service = e.getUri().getPath().contains("/storage") ? "Storage" : "Analysis";
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", service + " Service is unavailable."));
        } catch (Exception e) {
            if (org.springframework.core.NestedExceptionUtils.getMostSpecificCause(e) instanceof TimeoutException) {
                return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                        .body(Map.of("error", "Service did not respond in time."));
            }
            return ResponseEntity.internalServerError().body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/assignments/{assignmentId}/reports")
    public ResponseEntity<?> getReports(@PathVariable String assignmentId) {
        try {
            List<?> reports = analysisClient.get()
                    .uri("/api/analysis/assignments/{id}/reports", assignmentId)
                    .retrieve()
                    .bodyToMono(List.class)
                    .timeout(Duration.ofSeconds(5))
                    .block();

            List<?> submissions = storageClient.get()
                    .uri("/api/storage/assignments/{id}/submissions", assignmentId)
                    .retrieve()
                    .bodyToMono(List.class)
                    .timeout(Duration.ofSeconds(5))
                    .block();

            Map<String, String> names = new HashMap<>();
            if (submissions != null) {
                for (Object sub : submissions) {
                    Map<?, ?> map = (Map<?, ?>) sub;
                    names.put(map.get("id").toString(), map.get("studentName").toString());
                }
            }

            if (reports != null) {
                for (Object rep : reports) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> map = (Map<String, Object>) rep;
                    String subId = map.get("submissionId").toString();
                    map.put("studentName", names.getOrDefault(subId, "Unknown"));
                }
            }

            return ResponseEntity.ok(reports);
        } catch (WebClientResponseException e) {
            return ResponseEntity.status(e.getStatusCode())
                    .body(Map.of("error", "Service error: " + e.getResponseBodyAsString()));
        } catch (WebClientRequestException e) {
            String service = e.getUri().getPath().contains("/storage") ? "Storage" : "Analysis";
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", service + " Service is unavailable."));
        } catch (Exception e) {
            if (org.springframework.core.NestedExceptionUtils.getMostSpecificCause(e) instanceof TimeoutException) {
                return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                        .body(Map.of("error", "Service did not respond in time."));
            }
            return ResponseEntity.internalServerError().body(Map.of("error", String.valueOf(e.getMessage())));
        }
    }
}