package com.byteforge.setorabackend.business.transfer;

import com.byteforge.setorabackend.business.transfer.dtos.BusinessTransferResponseDto;
import com.byteforge.setorabackend.business.transfer.dtos.CreateTransferRequestDto;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class BusinessTransferController {

    private final BusinessTransferService transferService;

    @PostMapping("/api/businesses/{businessId}/transfers")
    public ResponseEntity<BusinessTransferResponseDto> requestTransfer(
            @PathVariable int businessId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateTransferRequestDto request) {
        int userId = Integer.parseInt(jwt.getSubject());
        BusinessTransferResponseDto created = transferService.requestTransfer(businessId, userId, request.email());

        return ResponseEntity.created(URI.create("/api/business-transfers/" + created.id()))
                .body(created);
    }

    @GetMapping("/api/businesses/{businessId}/transfers/pending")
    public ResponseEntity<BusinessTransferResponseDto> getPendingTransferForBusiness(
            @PathVariable int businessId, @AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.parseInt(jwt.getSubject());
        return transferService
                .getPendingTransferForBusiness(businessId, userId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/api/business-transfers/pending")
    public ResponseEntity<List<BusinessTransferResponseDto>> getPendingTransfers(@AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.parseInt(jwt.getSubject());
        return ResponseEntity.ok(transferService.getPendingTransfersForUser(userId));
    }

    @GetMapping("/api/business-transfers/{transferId}")
    public ResponseEntity<BusinessTransferResponseDto> getTransfer(
            @PathVariable int transferId, @AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.parseInt(jwt.getSubject());
        return ResponseEntity.ok(transferService.getTransfer(transferId, userId));
    }

    @PostMapping("/api/business-transfers/{transferId}/accept")
    public ResponseEntity<BusinessTransferResponseDto> acceptTransfer(
            @PathVariable int transferId, @AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.parseInt(jwt.getSubject());
        return ResponseEntity.ok(transferService.acceptTransfer(transferId, userId));
    }

    @PostMapping("/api/business-transfers/{transferId}/decline")
    public ResponseEntity<BusinessTransferResponseDto> declineTransfer(
            @PathVariable int transferId, @AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.parseInt(jwt.getSubject());
        return ResponseEntity.ok(transferService.declineTransfer(transferId, userId));
    }

    @PostMapping("/api/business-transfers/{transferId}/cancel")
    public ResponseEntity<BusinessTransferResponseDto> cancelTransfer(
            @PathVariable int transferId, @AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.parseInt(jwt.getSubject());
        return ResponseEntity.ok(transferService.cancelTransfer(transferId, userId));
    }
}
