package com.klleriston.rinhaBackend2025.service;

import com.klleriston.rinhaBackend2025.dtos.HealthStatus;
import com.klleriston.rinhaBackend2025.enums.ProcessorType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class HealthCheckService {

    private final Map<ProcessorType, HealthStatus> cache = new ConcurrentHashMap<>();
    private final RestTemplate restTemplate = new RestTemplate();

    //VAI PRA ENV
    private final String defaultProcessorUrl = "http://default-processor:8080";
    private final String fallbackProcessorUrl = "http://fallback-processor:8080";

    @Scheduled(fixedDelay = 5000) // 5 segundos
    public void refreshDefaultHealth() {
        HealthStatus status = checkHealth(defaultProcessorUrl);
        cache.put(ProcessorType.DEFAULT, status);
    }

    @Scheduled(fixedDelay = 5000) // 5 segundos
    public void refreshFallbackHealth() {
        HealthStatus status = checkHealth(fallbackProcessorUrl);
        cache.put(ProcessorType.FALLBACK, status);
    }

    private HealthStatus checkHealth(String baseUrl) {
        try {
            String url = baseUrl + "/payments/service-health";
            Map<String, Object> response = restTemplate.getForObject(url, Map.class);

            boolean healthy = !Boolean.TRUE.equals(response.get("failure"));
            int delay = (Integer) response.getOrDefault("delay", 0);

            return new HealthStatus(healthy, delay, Instant.now());
        } catch (Exception e) {
            return new HealthStatus(false, 999999, Instant.now());
        }
    }

    public HealthStatus getHealthStatus(ProcessorType type) {
        return cache.getOrDefault(
                type,
                new HealthStatus(false, 999999, Instant.now())
        );
    }

    public ProcessorType selectBestProcessor() {
        HealthStatus defaultHealth = getHealthStatus(ProcessorType.DEFAULT);
        HealthStatus fallbackHealth = getHealthStatus(ProcessorType.FALLBACK);

        if (defaultHealth.healthy() && defaultHealth.delay() < 300) {
            return ProcessorType.DEFAULT;
        }

        if (fallbackHealth.healthy()) {
            return ProcessorType.FALLBACK;
        }

        return ProcessorType.DEFAULT;
    }
}
