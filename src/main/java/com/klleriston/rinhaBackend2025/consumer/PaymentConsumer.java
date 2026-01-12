package com.klleriston.rinhaBackend2025.consumer;

import com.klleriston.rinhaBackend2025.config.RabbitMQConfig;
import com.klleriston.rinhaBackend2025.service.PaymentProcessorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class PaymentConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentConsumer.class);
    private static final int MAX_RETRIES = 5;

    private final PaymentProcessorService processorService;
    private final RabbitTemplate rabbitTemplate;

    public PaymentConsumer(
            PaymentProcessorService processorService,
            RabbitTemplate rabbitTemplate
    ) {
        this.processorService = processorService;
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_QUEUE)
    public void consumePayment(UUID correlationId, Message message) {
        try {
            log.info("Processing payment from queue: {}", correlationId);
            processorService.processPayment(correlationId);

        } catch (Exception e) {
            log.error("Error processing payment {}: {}", correlationId, e.getMessage());
            handleRetry(correlationId, message);
        }
    }

    private void handleRetry(UUID correlationId, Message message) {
        Integer retryCount = getRetryCount(message);

        if (retryCount >= MAX_RETRIES) {
            log.error("Payment {} exceeded max retries ({}), giving up",
                    correlationId, MAX_RETRIES);
            return;
        }

        log.warn("Retrying payment {} (attempt {}/{})",
                correlationId, retryCount + 1, MAX_RETRIES);

        long delayMs = 5000L * (long) Math.pow(2, retryCount);

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.PAYMENT_DLX,
                "payments.dlq.routing",
                correlationId,
                msg -> {
                    msg.getMessageProperties().setExpiration(String.valueOf(delayMs));
                    msg.getMessageProperties().setHeader("x-retry-count", retryCount + 1);
                    return msg;
                }
        );
    }

    private Integer getRetryCount(Message message) {
        Object retryCountHeader = message.getMessageProperties()
                .getHeader("x-retry-count");
        return retryCountHeader != null ? (Integer) retryCountHeader : 0;
    }
}
