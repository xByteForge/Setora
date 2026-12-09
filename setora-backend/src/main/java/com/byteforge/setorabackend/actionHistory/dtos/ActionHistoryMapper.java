package com.byteforge.setorabackend.actionHistory.dtos;

import com.byteforge.setorabackend.actionHistory.ActionHistoryEntry;

public final class ActionHistoryMapper {

    private ActionHistoryMapper() {}

    public static ActionHistoryResponseDto toResponseDto(ActionHistoryEntry entry) {
        return new ActionHistoryResponseDto(
                entry.getId(), entry.getType(), entry.getTitle(), entry.getPayload(), entry.getOccurredAt());
    }
}
