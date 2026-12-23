package com.byteforge.setorabackend.business.transfer.events;

import com.byteforge.setorabackend.business.transfer.BusinessTransfer;

/**
 * What the users see about a business transfer in their history, frozen at the time of the action.
 * Both user ids are kept so the other side of the transfer can be notified.
 */
public record BusinessTransferSnapshot(
        int transferId,
        int businessId,
        String businessName,
        int fromUserId,
        String fromUserName,
        int toUserId,
        String toUserName) {

    public static BusinessTransferSnapshot from(BusinessTransfer transfer) {
        return new BusinessTransferSnapshot(
                transfer.getId(),
                transfer.getBusiness().getId(),
                transfer.getBusiness().getName(),
                transfer.getFromUser().getId(),
                transfer.getFromUser().getName(),
                transfer.getToUser().getId(),
                transfer.getToUser().getName());
    }
}
