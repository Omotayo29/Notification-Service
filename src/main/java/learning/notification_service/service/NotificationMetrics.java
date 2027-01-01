package learning.notification_service.service;

import learning.notification_service.model.NotificationChannel;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;

@Service
public class NotificationMetrics {
    private final MeterRegistry meterRegistry;

    public NotificationMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void accepted(NotificationChannel channel) {
        increment("notifications.accepted", channel);
    }

    public void deliveryAttempted(NotificationChannel channel) {
        increment("notifications.delivery.attempted", channel);
    }

    public void deliveryRetried(NotificationChannel channel) {
        increment("notifications.delivery.retried", channel);
    }

    public void delivered(NotificationChannel channel) {
        increment("notifications.delivery.succeeded", channel);
    }

    public void deliveryFailed(NotificationChannel channel) {
        increment("notifications.delivery.failed", channel);
    }

    public void deadLettered(NotificationChannel channel) {
        increment("notifications.dead_lettered", channel);
    }

    public void requeued(NotificationChannel channel) {
        increment("notifications.admin_requeued", channel);
    }

    private void increment(String metricName, NotificationChannel channel) {
        meterRegistry.counter(metricName, "channel", channel.name()).increment();
    }
}
