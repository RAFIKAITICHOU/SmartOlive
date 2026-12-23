package com.olive.platform.dataset.config;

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
    public TopicExchange oliveEventsExchange(@Value("${app.rabbitmq.exchange:olive.events}") String name) {
        return new TopicExchange(name, true, false);
    }

    @Bean
    public DirectExchange oliveDeadLetterExchange(@Value("${app.rabbitmq.dlx-exchange:olive.events.dlx}") String name) {
        return new DirectExchange(name, true, false);
    }

    @Bean
    public Queue reviewCorrectedDlq(@Value("${app.rabbitmq.review-corrected-dlq:dataset.review.corrected.dlq}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Queue reviewCorrectedQueue(
            @Value("${app.rabbitmq.review-corrected-queue:dataset.review.corrected.queue}") String name,
            @Value("${app.rabbitmq.dlx-exchange:olive.events.dlx}") String dlx,
            @Value("${app.rabbitmq.review-corrected-dlq:dataset.review.corrected.dlq}") String dlqKey
    ) {
        return QueueBuilder.durable(name)
                .withArgument("x-dead-letter-exchange", dlx)
                .withArgument("x-dead-letter-routing-key", dlqKey)
                .build();
    }

    @Bean
    public Binding reviewCorrectedBinding(
            Queue reviewCorrectedQueue,
            TopicExchange oliveEventsExchange,
            @Value("${app.rabbitmq.routing-keys.review-corrected:review.corrected}") String key
    ) {
        return BindingBuilder.bind(reviewCorrectedQueue).to(oliveEventsExchange).with(key);
    }

    @Bean
    public Binding reviewCorrectedDlqBinding(
            Queue reviewCorrectedDlq,
            DirectExchange oliveDeadLetterExchange,
            @Value("${app.rabbitmq.review-corrected-dlq:dataset.review.corrected.dlq}") String key
    ) {
        return BindingBuilder.bind(reviewCorrectedDlq).to(oliveDeadLetterExchange).with(key);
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
