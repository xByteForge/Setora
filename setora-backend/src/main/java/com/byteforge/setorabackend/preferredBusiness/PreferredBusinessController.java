package com.byteforge.setorabackend.preferredBusiness;

import com.byteforge.setorabackend.preferredBusiness.dtos.PreferredBusinessResponseDto;
import java.util.List;
import java.util.Objects;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/preferred-businesses")
@RequiredArgsConstructor
public class PreferredBusinessController {

    private final PreferredBusinessService preferredBusinessService;

    @GetMapping
    public ResponseEntity<@NonNull List<PreferredBusinessResponseDto>> getPreferredBusinesses(
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(preferredBusinessService.getPreferredBusinesses(currentUserId(jwt)));
    }

    @PostMapping("/{businessId}")
    public ResponseEntity<@NonNull PreferredBusinessResponseDto> addPreferredBusiness(
            @AuthenticationPrincipal Jwt jwt, @PathVariable int businessId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(preferredBusinessService.addPreferredBusiness(currentUserId(jwt), businessId));
    }

    @DeleteMapping("/{businessId}")
    public ResponseEntity<Void> removePreferredBusiness(
            @AuthenticationPrincipal Jwt jwt, @PathVariable int businessId) {
        preferredBusinessService.removePreferredBusiness(currentUserId(jwt), businessId);
        return ResponseEntity.noContent().build();
    }

    private int currentUserId(Jwt jwt) {
        return Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
    }
}
