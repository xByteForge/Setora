package com.byteforge.setorabackend.actionHistory;

import com.byteforge.setorabackend.actionHistory.dtos.ActionHistoryMapper;
import com.byteforge.setorabackend.actionHistory.dtos.ActionHistoryResponseDto;
import com.byteforge.setorabackend.common.PaginationParams;
import lombok.RequiredArgsConstructor;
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
    public PagedModel<ActionHistoryResponseDto> getMyHistory(int actorId, PaginationParams pageParams) {
        Pageable newestFirst = PageRequest.of(
                pageParams.page(),
                pageParams.size(),
                Sort.by(Sort.Direction.DESC, "occurredAt").and(Sort.by(Sort.Direction.DESC, "id")));

        return new PagedModel<>(
                actionHistoryRepository.findByActorId(actorId, newestFirst).map(ActionHistoryMapper::toResponseDto));
    }
}
