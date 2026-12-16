package com.byteforge.setorabackend.actionHistory;

import com.byteforge.setorabackend.common.event.DomainEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Saves every {@link DomainEvent} as an action history entry.
 * Runs inside the transaction of the publisher, just before it commits, so the entry
 * is committed or rolled back together with the action itself.
 */
@Component
@RequiredArgsConstructor
public class ActionHistoryRecorder {

    private final ActionHistoryRepository actionHistoryRepository;
    private final JsonMapper jsonMapper;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onDomainEvent(DomainEvent event) {
        // users only see their own actions, so an action without a known user is not recorded
        if (event.actorId() == null) {
            return;
        }

        ActionHistoryEntry entry = new ActionHistoryEntry();
        entry.setActorId(event.actorId());
        entry.setType(event.type());
        entry.setTitle(event.type().getTitle());
        entry.setPayload(event.payload() == null ? null : jsonMapper.writeValueAsString(event.payload()));
        entry.setOccurredAt(event.occurredAt());

        actionHistoryRepository.save(entry);
    }
}
