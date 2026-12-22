package com.stockapp.order.application.port.out;

public interface OutboxEventPort {
    void enqueue(String topic, String key, Object payload);
    boolean markEventProcessed(String eventId);
}
