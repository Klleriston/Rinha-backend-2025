package com.klleriston.rinhaBackend2025.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String PAYMENT_QUEUE = "payments.queue";
    public static final String PAYMENT_EXCHANGE = "payments.exchange";
    public static final String PAYMENT_ROUTING_KEY = "payments.routing";
    public static final String PAYMENT_DLQ = "payments.dlq";
    public static final String PAYMENT_DLX = "payments.dlx";

    @Bean
    public Queue paymentsQueue() {
        return QueueBuilder.durable(PAYMENT_QUEUE)
                .withArgument("x-dead-letter-exchange", PAYMENT_DLX)
                .withArgument("x-dead-letter-routing-key", "payments.dlq.routing")
                .build();
    }

    @Bean
    public Queue paymentsDLQ() {
        return QueueBuilder.durable(PAYMENT_DLQ)
                .withArgument("x-message-ttl", 5000)
                .withArgument("x-dead-letter-exchange", PAYMENT_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", PAYMENT_ROUTING_KEY)
                .build();
    }

    @Bean
    public DirectExchange paymentsExchange() {
        return new DirectExchange(PAYMENT_EXCHANGE);
    }

    @Bean
    public DirectExchange paymentsDLX() {
        return new DirectExchange(PAYMENT_DLX);
    }

    @Bean
    public Binding paymentsBinding() {
        return BindingBuilder
                .bind(paymentsQueue())
                .to(paymentsExchange())
                .with(PAYMENT_ROUTING_KEY);
    }

    @Bean
    public Binding paymentsDLQBinding() {
        return BindingBuilder
                .bind(paymentsDLQ())
                .to(paymentsDLX())
                .with("payments.dlq.routing");
    }

    @Bean
    public JacksonJsonMessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter());
        factory.setConcurrentConsumers(2);
        factory.setMaxConcurrentConsumers(4);
        factory.setPrefetchCount(10);
        return factory;
    }
}