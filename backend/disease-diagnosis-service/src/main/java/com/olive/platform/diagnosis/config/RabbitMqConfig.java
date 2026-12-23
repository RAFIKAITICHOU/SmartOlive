package com.olive.platform.diagnosis.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    @Bean
    public TopicExchange oliveEventsExchange(@Value("${app.rabbitmq.exchange:olive.events}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public DirectExchange oliveDeadLetterExchange(@Value("${app.rabbitmq.dlx-exchange:olive.events.dlx}") String dlxName) {
        return new DirectExchange(dlxName, true, false);
    }

    @Bean
    public Queue imageUploadedDlq(@Value("${app.rabbitmq.image-uploaded-dlq:diagnosis.image.uploaded.dlq}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Queue imageUploadedQueue(
            @Value("${app.rabbitmq.image-uploaded-queue:diagnosis.image.uploaded.queue}") String name,
            @Value("${app.rabbitmq.dlx-exchange:olive.events.dlx}") String dlx,
            @Value("${app.rabbitmq.image-uploaded-dlq:diagnosis.image.uploaded.dlq}") String dlqRoutingKey
    ) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", dlx)
                .withArgument("x-dead-letter-routing-key", dlqRoutingKey)
                .build();
    }

    @Bean
    public Queue diagnosisRequestedDlq(@Value("${app.rabbitmq.diagnosis-requested-dlq:diagnosis.requested.dlq}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Queue diagnosisRequestedQueue(
            @Value("${app.rabbitmq.diagnosis-requested-queue:diagnosis.requested.queue}") String name,
            @Value("${app.rabbitmq.dlx-exchange:olive.events.dlx}") String dlx,
            @Value("${app.rabbitmq.diagnosis-requested-dlq:diagnosis.requested.dlq}") String dlqRoutingKey
    ) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", dlx)
                .withArgument("x-dead-letter-routing-key", dlqRoutingKey)
                .build();
    }

    @Bean
    public Binding imageUploadedBinding(
            Queue imageUploadedQueue,
            TopicExchange oliveEventsExchange,
            @Value("${app.rabbitmq.routing-keys.image-uploaded:image.uploaded}") String routingKey
    ) {
        return BindingBuilder.bind(imageUploadedQueue).to(oliveEventsExchange).with(routingKey);
    }

    @Bean
    public Binding imageUploadedDlqBinding(
            Queue imageUploadedDlq,
            DirectExchange oliveDeadLetterExchange,
            @Value("${app.rabbitmq.image-uploaded-dlq:diagnosis.image.uploaded.dlq}") String dlqRoutingKey
    ) {
        return BindingBuilder.bind(imageUploadedDlq).to(oliveDeadLetterExchange).with(dlqRoutingKey);
    }

    @Bean
    public Binding diagnosisRequestedBinding(
            Queue diagnosisRequestedQueue,
            TopicExchange oliveEventsExchange,
            @Value("${app.rabbitmq.routing-keys.diagnosis-requested:diagnosis.requested}") String routingKey
    ) {
        return BindingBuilder.bind(diagnosisRequestedQueue).to(oliveEventsExchange).with(routingKey);
    }

    @Bean
    public Binding diagnosisRequestedDlqBinding(
            Queue diagnosisRequestedDlq,
            DirectExchange oliveDeadLetterExchange,
            @Value("${app.rabbitmq.diagnosis-requested-dlq:diagnosis.requested.dlq}") String dlqRoutingKey
    ) {
        return BindingBuilder.bind(diagnosisRequestedDlq).to(oliveDeadLetterExchange).with(dlqRoutingKey);
    }

    @Bean
    public Queue reviewConfirmedQueue(
            @Value("${app.rabbitmq.review-confirmed-queue:diagnosis.review.confirmed.queue}") String name
    ) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Binding reviewConfirmedBinding(
            Queue reviewConfirmedQueue,
            TopicExchange oliveEventsExchange
    ) {
        return BindingBuilder.bind(reviewConfirmedQueue).to(oliveEventsExchange).with("review.confirmed");
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
