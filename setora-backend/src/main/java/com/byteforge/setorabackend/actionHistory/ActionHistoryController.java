package com.byteforge.setorabackend.actionHistory;

import com.byteforge.setorabackend.actionHistory.dtos.ActionHistoryResponseDto;
import com.byteforge.setorabackend.common.PaginationParams;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/action-history")
@RequiredArgsConstructor
public class ActionHistoryController {

    private final ActionHistoryService actionHistoryService;

    @GetMapping
    public ResponseEntity<@NonNull PagedModel<@NonNull ActionHistoryResponseDto>> getMyHistory(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) List<String> types,
            @Valid @ModelAttribute PaginationParams pageParams) {
        return ResponseEntity.ok(actionHistoryService.getMyHistory(currentUserId(jwt), types, pageParams));
    }

    private int currentUserId(Jwt jwt) {
        return Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
    }
}
