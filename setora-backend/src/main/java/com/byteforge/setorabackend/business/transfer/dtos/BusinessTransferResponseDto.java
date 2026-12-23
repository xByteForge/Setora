package com.byteforge.setorabackend.business.transfer.dtos;

import com.byteforge.setorabackend.business.transfer.TransferStatus;
import java.time.Instant;

public record BusinessTransferResponseDto(
        int id,
        int businessId,
        String businessName,
        int fromUserId,
        String fromUserName,
        String fromUserEmail,
        int toUserId,
        String toUserName,
        String toUserEmail,
        TransferStatus status,
        Instant createdAt,
        Instant resolvedAt) {}
