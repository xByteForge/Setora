package com.byteforge.setorabackend.actionHistory;

import com.byteforge.setorabackend.actionHistory.dtos.ActionHistoryMapper;
import com.byteforge.setorabackend.actionHistory.dtos.ActionHistoryResponseDto;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ActionHistoryService {

    private final ActionHistoryRepository actionHistoryRepository;

    @Transactional(readOnly = true)
    public PagedModel<ActionHistoryResponseDto> getMyHistory(
            int actorId, List<String> types, PaginationParams pageParams) {
        Pageable pageable = newestFirst(pageParams);
        Page<ActionHistoryEntry> entries = (types == null || types.isEmpty())
                ? actionHistoryRepository.findByActorId(actorId, pageable)
                : actionHistoryRepository.findByActorIdAndTypeIn(actorId, parseTypes(types), pageable);

        return new PagedModel<>(entries.map(ActionHistoryMapper::toResponseDto));
    }

    private List<ActionType> parseTypes(List<String> types) {
        return types.stream().map(ActionHistoryService::parseType).toList();
    }

    private static ActionType parseType(String type) {
        try {
            return ActionType.valueOf(type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidInputException("Invalid action type: " + type);
        }
    }

    private Pageable newestFirst(PaginationParams pageParams) {
        return PageRequest.of(
                pageParams.page(),
                pageParams.size(),
                Sort.by(Sort.Direction.DESC, "occurredAt").and(Sort.by(Sort.Direction.DESC, "id")));
    }
}
