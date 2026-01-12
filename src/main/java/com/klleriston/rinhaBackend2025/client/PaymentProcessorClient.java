package com.klleriston.rinhaBackend2025.client;

import com.klleriston.rinhaBackend2025.enums.ProcessorType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Component
public class PaymentProcessorClient {

    private final RestTemplate restTemplate = new RestTemplate();

    private final String defaultProcessorUrl = "http://default-processor:8080";
    private final String fallbackProcessorUrl = "http://fallback-processor:8080";

    public ProcessorResponse processPayment(UUID correlationId, BigDecimal amount, ProcessorType processorType) {
        String baseUrl = processorType == ProcessorType.DEFAULT
                ? defaultProcessorUrl
                : fallbackProcessorUrl;

        String url = baseUrl + "/payments";

        Map<String, Object> requestBody = Map.of(
                "correlationId", correlationId.toString(),
                "amount", amount
        );

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    url,
                    requestBody,
                    Map.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                return new ProcessorResponse(true, processorType);
            }

            return new ProcessorResponse(false, processorType);

        } catch (Exception e) {
            return new ProcessorResponse(false, processorType);
        }
    }

    public record ProcessorResponse(boolean success, ProcessorType processorUsed) {
    }
}
