package com.example.demo.mq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for asynchronous inference & conversion tasks with dead-letter queue (DLQ).
 */
@Configuration
public class RabbitMqConfig {

    public static final String TASK_EXCHANGE = "modelforge.task.exchange";
    public static final String TASK_QUEUE = "modelforge.task.queue";
    public static final String TASK_ROUTING_KEY = "task.submit";

    public static final String TASK_DLX = "modelforge.task.dlx";
    public static final String TASK_DLQ = "modelforge.task.dlq";
    public static final String TASK_DLQ_ROUTING_KEY = "task.dead";

    @Bean
    public DirectExchange taskExchange() {
        return new DirectExchange(TASK_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange taskDeadLetterExchange() {
        return new DirectExchange(TASK_DLX, true, false);
    }

    @Bean
    public Queue taskQueue() {
        return QueueBuilder.durable(TASK_QUEUE)
                .withArgument("x-dead-letter-exchange", TASK_DLX)
                .withArgument("x-dead-letter-routing-key", TASK_DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue taskDeadLetterQueue() {
        return QueueBuilder.durable(TASK_DLQ).build();
    }

    @Bean
    public Binding taskQueueBinding(Queue taskQueue, DirectExchange taskExchange) {
        return BindingBuilder.bind(taskQueue).to(taskExchange).with(TASK_ROUTING_KEY);
    }

    @Bean
    public Binding taskDeadLetterBinding(Queue taskDeadLetterQueue, DirectExchange taskDeadLetterExchange) {
        return BindingBuilder.bind(taskDeadLetterQueue).to(taskDeadLetterExchange).with(TASK_DLQ_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
