package com.documind.client;

import com.documind.config.RagServiceProperties;
import com.documind.config.RequestIdFilter;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RagClientConfig {

    static final String API_KEY_HEADER = "X-Internal-Api-Key";

    @Bean
    public RestClient ragRestClient(RestClient.Builder builder, RagServiceProperties properties) {
        return build(builder, properties, properties.readTimeout());
    }

    /** A short timeout, so a hanging RAG service cannot stall health checks. */
    @Bean
    public RestClient ragHealthRestClient(RestClient.Builder builder, RagServiceProperties properties) {
        return build(builder, properties, properties.healthTimeout());
    }

    @Bean
    public RestClient ragIngestRestClient(RestClient.Builder builder, RagServiceProperties properties) {
        return build(builder, properties, properties.ingestTimeout());
    }

    private static RestClient build(RestClient.Builder builder, RagServiceProperties properties, Duration timeout) {
        // Uvicorn does not support the HTTP/2 upgrade that the JDK client attempts by default.
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        return builder
                .baseUrl(properties.baseUrl().toString())
                .defaultHeader(API_KEY_HEADER, properties.apiKey())
                .requestInterceptor((request, body, execution) -> {
                    String requestId = MDC.get(RequestIdFilter.MDC_KEY);
                    if (requestId != null) {
                        request.getHeaders().set(RequestIdFilter.HEADER, requestId);
                    }
                    return execution.execute(request, body);
                })
                .requestFactory(requestFactory)
                .build();
    }
}
