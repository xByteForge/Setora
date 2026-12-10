package com.byteforge.setorabackend.actionHistory;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.actionHistory.dtos.ActionHistoryResponseDto;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;

@ExtendWith(MockitoExtension.class)
class ActionHistoryServiceTest {

    @Mock
    private ActionHistoryRepository actionHistoryRepository;

    @InjectMocks
    private ActionHistoryService actionHistoryService;

    // region getMyHistory

    @Test
    void getMyHistory_entriesExist_returnsMappedPageNewestFirst() {
        ActionHistoryEntry entry = entry(1L, ActionType.APPOINTMENT_CANCELLED, "{\"serviceName\":\"Tuns\"}");
        when(actionHistoryRepository.findByActorId(eq(100), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(entry), inv.getArgument(1), 1));

        PagedModel<ActionHistoryResponseDto> result =
                actionHistoryService.getMyHistory(100, null, new PaginationParams(0, 10));

        assertEquals(1, result.getContent().size());
        ActionHistoryResponseDto dto = result.getContent().getFirst();
        assertEquals(1L, dto.id());
        assertEquals(ActionType.APPOINTMENT_CANCELLED, dto.type());
        assertEquals("Appointment cancelled", dto.title());
        assertEquals("{\"serviceName\":\"Tuns\"}", dto.payload());
        assertEquals(entry.getOccurredAt(), dto.occurredAt());
        assertEquals(1, result.getMetadata().totalElements());

        Pageable pageable = capturePageable();
        assertEquals(0, pageable.getPageNumber());
        assertEquals(10, pageable.getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                pageable.getSort().getOrderFor("occurredAt").getDirection());
        assertEquals(Sort.Direction.DESC, pageable.getSort().getOrderFor("id").getDirection());
    }

    @Test
    void getMyHistory_noEntries_returnsEmptyPageWithDefaultSize() {
        when(actionHistoryRepository.findByActorId(eq(100), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        PagedModel<ActionHistoryResponseDto> result =
                actionHistoryService.getMyHistory(100, null, new PaginationParams(null, null));

        assertTrue(result.getContent().isEmpty());
        assertEquals(20, capturePageable().getPageSize());
    }

    @Test
    void getMyHistory_typesGiven_queriesByActorIdAndTypes() {
        ActionHistoryEntry entry = entry(2L, ActionType.REVIEW_CREATED, "{}");
        when(actionHistoryRepository.findByActorIdAndTypeIn(eq(100), any(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(entry), inv.getArgument(2), 1));

        PagedModel<ActionHistoryResponseDto> result = actionHistoryService.getMyHistory(
                100, List.of("REVIEW_CREATED", "APPOINTMENT_CREATED"), new PaginationParams(0, 10));

        assertEquals(1, result.getContent().size());
        assertEquals(ActionType.REVIEW_CREATED, result.getContent().getFirst().type());
        verify(actionHistoryRepository)
                .findByActorIdAndTypeIn(
                        eq(100),
                        eq(List.of(ActionType.REVIEW_CREATED, ActionType.APPOINTMENT_CREATED)),
                        any(Pageable.class));
        verify(actionHistoryRepository, never()).findByActorId(anyInt(), any(Pageable.class));
    }

    @Test
    void getMyHistory_emptyTypes_returnsAllEntries() {
        ActionHistoryEntry entry = entry(3L, ActionType.BUSINESS_CREATED, "{}");
        when(actionHistoryRepository.findByActorId(eq(100), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(entry), inv.getArgument(1), 1));

        PagedModel<ActionHistoryResponseDto> result =
                actionHistoryService.getMyHistory(100, List.of(), new PaginationParams(0, 10));

        assertEquals(1, result.getContent().size());
        verify(actionHistoryRepository, never()).findByActorIdAndTypeIn(anyInt(), any(), any(Pageable.class));
    }

    @Test
    void getMyHistory_typesGivenNoEntries_returnsEmptyList() {
        when(actionHistoryRepository.findByActorIdAndTypeIn(eq(100), any(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(2), 0));

        PagedModel<ActionHistoryResponseDto> result =
                actionHistoryService.getMyHistory(100, List.of("BUSINESS_DELETED"), new PaginationParams(0, 10));

        assertTrue(result.getContent().isEmpty());
        assertEquals(0, result.getMetadata().totalElements());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"appointment_created", "Appointment_cReated", "APPOINTMENT_CREATED", " appointment_created "})
    void getMyHistory_typeInAnyCase_queriesByMatchingActionType(String type) {
        when(actionHistoryRepository.findByActorIdAndTypeIn(eq(100), any(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(2), 0));

        actionHistoryService.getMyHistory(100, List.of(type), new PaginationParams(0, 10));

        verify(actionHistoryRepository)
                .findByActorIdAndTypeIn(eq(100), eq(List.of(ActionType.APPOINTMENT_CREATED)), any(Pageable.class));
    }

    @Test
    void getMyHistory_unknownType_throwsInvalidInputException() {
        assertThrows(
                InvalidInputException.class,
                () -> actionHistoryService.getMyHistory(100, List.of("NOT_A_TYPE"), new PaginationParams(0, 10)));

        verifyNoInteractions(actionHistoryRepository);
    }

    // endregion

    // region helpers

    private Pageable capturePageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(actionHistoryRepository).findByActorId(eq(100), captor.capture());
        return captor.getValue();
    }

    private ActionHistoryEntry entry(Long id, ActionType type, String payload) {
        ActionHistoryEntry e = new ActionHistoryEntry();
        e.setId(id);
        e.setActorId(100);
        e.setType(type);
        e.setTitle(type.getTitle());
        e.setPayload(payload);
        e.setOccurredAt(Instant.parse("2026-12-09T10:00:00Z"));
        return e;
    }

    // endregion
}
