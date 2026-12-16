package com.byteforge.setorabackend.actionHistory.dtos;

import com.byteforge.setorabackend.common.event.ActionType;
import com.fasterxml.jackson.annotation.JsonRawValue;
import java.time.Instant;

public record ActionHistoryResponseDto(
        long id,
        ActionType type,
        String title,
        @JsonRawValue String payload,
        Instant occurredAt) {}
