package studying.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Value("${STORAGE_URL:http://localhost:8081}")
    private String storageUrl;

    @Value("${ANALYSIS_URL:http://localhost:8082}")
    private String analysisUrl;

    @Bean
    public WebClient storageClient(WebClient.Builder builder) {
        return builder.baseUrl(storageUrl).build();
    }

    @Bean
    public WebClient analysisClient(WebClient.Builder builder) {
        return builder.baseUrl(analysisUrl).build();
    }
}
