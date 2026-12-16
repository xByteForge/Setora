package com.byteforge.setorabackend.actionHistory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ActionHistoryRecorderTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-12-09T10:15:30Z");

    private record SamplePayload(String serviceName, String businessName) {}

    @Mock
    private ActionHistoryRepository actionHistoryRepository;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private ActionHistoryRecorder recorder;

    @BeforeEach
    void setUp() {
        recorder = new ActionHistoryRecorder(actionHistoryRepository, jsonMapper);
    }

    // region onDomainEvent

    @Test
    void onDomainEvent_validEvent_savesEntryWithJsonPayloadAndEnumTitle() {
        DomainEvent event = new DomainEvent(
                ActionType.APPOINTMENT_CANCELLED, 100, OCCURRED_AT, new SamplePayload("Tuns", "Studio Coafura"));

        recorder.onDomainEvent(event);

        ActionHistoryEntry saved = captureSavedEntry();
        assertEquals(100, saved.getActorId());
        assertEquals(ActionType.APPOINTMENT_CANCELLED, saved.getType());
        assertEquals("Appointment cancelled", saved.getTitle());
        assertEquals(OCCURRED_AT, saved.getOccurredAt());
        JsonNode payload = jsonMapper.readTree(saved.getPayload());
        assertEquals("Tuns", payload.get("serviceName").asString());
        assertEquals("Studio Coafura", payload.get("businessName").asString());
    }

    @Test
    void onDomainEvent_nullPayload_savesEntryWithNullPayload() {
        DomainEvent event = new DomainEvent(ActionType.BUSINESS_CREATED, 7, OCCURRED_AT, null);

        recorder.onDomainEvent(event);

        ActionHistoryEntry saved = captureSavedEntry();
        assertNull(saved.getPayload());
        assertEquals("Business created", saved.getTitle());
    }

    @Test
    void onDomainEvent_nullActor_savesNothing() {
        DomainEvent event =
                new DomainEvent(ActionType.APPOINTMENT_CANCELLED, null, OCCURRED_AT, new SamplePayload("x", "y"));

        recorder.onDomainEvent(event);

        verifyNoInteractions(actionHistoryRepository);
    }

    // endregion

    // region helpers

    private ActionHistoryEntry captureSavedEntry() {
        ArgumentCaptor<ActionHistoryEntry> captor = ArgumentCaptor.forClass(ActionHistoryEntry.class);
        verify(actionHistoryRepository).save(captor.capture());
        return captor.getValue();
    }

    // endregion
}
