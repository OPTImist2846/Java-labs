package com.example.fpvmaintenance.messaging;

import com.example.fpvfleet.common.event.FleetEvents;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MessagingConfig {

    public static final String DRONE_REGISTERED_QUEUE = "maintenance.drone-registered";
    public static final String FLIGHT_LOGGED_QUEUE = "maintenance.flight-logged";
    public static final String DRONE_DECOMMISSIONED_QUEUE = "maintenance.drone-decommissioned";
    public static final String DEAD_LETTER_EXCHANGE = "maintenance.dlx";
    public static final String DEAD_LETTER_QUEUE = "maintenance.dead-letters";

    @Bean
    public Declarables maintenanceTopology() {
        TopicExchange fleetEvents = new TopicExchange(FleetEvents.EXCHANGE, true, false);
        DirectExchange deadLetters = new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
        Queue deadLetterQueue = QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
        Queue registered = durableQueue(DRONE_REGISTERED_QUEUE);
        Queue flights = durableQueue(FLIGHT_LOGGED_QUEUE);
        Queue decommissioned = durableQueue(DRONE_DECOMMISSIONED_QUEUE);
        return new Declarables(
                fleetEvents, deadLetters, deadLetterQueue, registered, flights, decommissioned,
                BindingBuilder.bind(registered).to(fleetEvents).with(FleetEvents.DRONE_REGISTERED),
                BindingBuilder.bind(flights).to(fleetEvents).with(FleetEvents.FLIGHT_LOGGED),
                BindingBuilder.bind(decommissioned).to(fleetEvents).with(FleetEvents.DRONE_DECOMMISSIONED),
                deadLetterBinding(deadLetterQueue, deadLetters));
    }

    @Bean
    public MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    private Queue durableQueue(String name) {
        return QueueBuilder.durable(name)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .build();
    }

    private Binding deadLetterBinding(Queue queue, DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(DEAD_LETTER_QUEUE);
    }
}
