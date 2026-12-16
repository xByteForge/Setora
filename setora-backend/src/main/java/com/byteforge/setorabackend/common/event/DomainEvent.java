package com.byteforge.setorabackend.common.event;

import java.time.Instant;
import java.util.Objects;

/**
 * Something that happened in the application and that other features may react to.
 *
 * @param type       what happened
 * @param actorId    the user who performed the action, null for guests or the system
 * @param occurredAt when it happened
 * @param payload    a snapshot of the affected object, holding what is shown to the user (a small record, never an entity)
 */
public record DomainEvent(ActionType type, Integer actorId, Instant occurredAt, Object payload) {

    public DomainEvent {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }

    public static DomainEvent of(ActionType type, Integer actorId, Object payload) {
        return new DomainEvent(type, actorId, Instant.now(), payload);
    }
}
