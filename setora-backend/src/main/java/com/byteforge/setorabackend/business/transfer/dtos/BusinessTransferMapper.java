package com.byteforge.setorabackend.business.transfer.dtos;

import com.byteforge.setorabackend.business.transfer.BusinessTransfer;

public final class BusinessTransferMapper {

    private BusinessTransferMapper() {}

    public static BusinessTransferResponseDto toResponseDto(BusinessTransfer transfer) {
        return new BusinessTransferResponseDto(
                transfer.getId(),
                transfer.getBusiness().getId(),
                transfer.getBusiness().getName(),
                transfer.getFromUser().getId(),
                transfer.getFromUser().getName(),
                transfer.getFromUser().getEmail(),
                transfer.getToUser().getId(),
                transfer.getToUser().getName(),
                transfer.getToUser().getEmail(),
                transfer.getStatus(),
                transfer.getCreatedAt(),
                transfer.getResolvedAt());
    }
}
