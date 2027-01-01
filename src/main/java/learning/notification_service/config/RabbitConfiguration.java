package learning.notification_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfiguration {
    public static final String EMAIL_QUEUE = "notification.email";
    public static final String SMS_QUEUE = "notification.sms";
    public static final String NOTIFICATION_EXCHANGE = "notification.exchange";
    public static final String EMAIL_ROUTING_KEY = "notification.email";
    public static final String SMS_ROUTING_KEY = "notification.sms";
    public static final String EMAIL_RETRY_AFTER_FIRST_ATTEMPT_QUEUE = "notification.email.retry.5s";
    public static final String EMAIL_RETRY_AFTER_SECOND_ATTEMPT_QUEUE = "notification.email.retry.30s";
    public static final String SMS_RETRY_AFTER_FIRST_ATTEMPT_QUEUE = "notification.sms.retry.5s";
    public static final String SMS_RETRY_AFTER_SECOND_ATTEMPT_QUEUE = "notification.sms.retry.30s";
    public static final String DEAD_LETTER_EXCHANGE = "notification.dead-letter.exchange";
    public static final String EMAIL_DEAD_LETTER_QUEUE = "notification.email.dlq";
    public static final String EMAIL_DEAD_LETTER_ROUTING_KEY = "notification.email.dead";
    public static final String EMAIL_ATTEMPT_HEADER = "x-notification-attempt";
    public static final int MAX_DELIVERY_ATTEMPTS = 3;
    public static final int MAX_EMAIL_ATTEMPTS = MAX_DELIVERY_ATTEMPTS;
    private static final int FIRST_RETRY_DELAY_MILLIS = 5_000;
    private static final int SECOND_RETRY_DELAY_MILLIS = 30_000;

    @Bean
    public Queue notificationEmailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE).build();
    }

    @Bean
    public Queue notificationSmsQueue() {
        return QueueBuilder.durable(SMS_QUEUE).build();
    }

    @Bean
    public DirectExchange notificationEmailExchange() {
        return new DirectExchange(NOTIFICATION_EXCHANGE, true, false);
    }

    @Bean
    public Binding sendEmailBinding(Queue notificationEmailQueue, DirectExchange notificationEmailExchange) {
        return BindingBuilder.bind(notificationEmailQueue)
                .to(notificationEmailExchange)
                .with(EMAIL_ROUTING_KEY);
    }

    @Bean
    public Binding sendSmsBinding(Queue notificationSmsQueue, DirectExchange notificationEmailExchange) {
        return BindingBuilder.bind(notificationSmsQueue)
                .to(notificationEmailExchange)
                .with(SMS_ROUTING_KEY);
    }

    @Bean
    public Queue notificationEmailRetryAfterFirstAttemptQueue() {
        return QueueBuilder.durable(EMAIL_RETRY_AFTER_FIRST_ATTEMPT_QUEUE)
                .withArgument("x-message-ttl", FIRST_RETRY_DELAY_MILLIS)
                .withArgument("x-dead-letter-exchange", NOTIFICATION_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", EMAIL_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue notificationEmailRetryAfterSecondAttemptQueue() {
        return QueueBuilder.durable(EMAIL_RETRY_AFTER_SECOND_ATTEMPT_QUEUE)
                .withArgument("x-message-ttl", SECOND_RETRY_DELAY_MILLIS)
                .withArgument("x-dead-letter-exchange", NOTIFICATION_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", EMAIL_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue notificationSmsRetryAfterFirstAttemptQueue() {
        return QueueBuilder.durable(SMS_RETRY_AFTER_FIRST_ATTEMPT_QUEUE)
                .withArgument("x-message-ttl", FIRST_RETRY_DELAY_MILLIS)
                .withArgument("x-dead-letter-exchange", NOTIFICATION_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", SMS_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue notificationSmsRetryAfterSecondAttemptQueue() {
        return QueueBuilder.durable(SMS_RETRY_AFTER_SECOND_ATTEMPT_QUEUE)
                .withArgument("x-message-ttl", SECOND_RETRY_DELAY_MILLIS)
                .withArgument("x-dead-letter-exchange", NOTIFICATION_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", SMS_ROUTING_KEY)
                .build();
    }

    @Bean
    public DirectExchange notificationDeadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationEmailDeadLetterQueue() {
        return QueueBuilder.durable(EMAIL_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding notificationEmailDeadLetterBinding(
            Queue notificationEmailDeadLetterQueue,
            DirectExchange notificationDeadLetterExchange) {
        return BindingBuilder.bind(notificationEmailDeadLetterQueue)
                .to(notificationDeadLetterExchange)
                .with(EMAIL_DEAD_LETTER_ROUTING_KEY);
    }
}
