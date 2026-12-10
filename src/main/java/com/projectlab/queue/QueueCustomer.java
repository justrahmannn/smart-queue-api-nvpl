package com.projectlab.queue;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QueueCustomer(
        long id,
        String name,
        Instant createdAt,
        CustomerStatus status,
        Integer position) {

    public QueueCustomer withPosition(int queuePosition) {
        return new QueueCustomer(id, name, createdAt, status, queuePosition);
    }
}
