package com.byteforge.setorabackend.business.transfer;

import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.business.transfer.dtos.BusinessTransferMapper;
import com.byteforge.setorabackend.business.transfer.dtos.BusinessTransferResponseDto;
import com.byteforge.setorabackend.business.transfer.events.BusinessTransferSnapshot;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserRole;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessTransferService {

    private static final String PENDING_EXISTS = "This business already has a pending transfer request.";

    private final BusinessTransferRepository transferRepository;
    private final BusinessService businessService;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public BusinessTransferResponseDto requestTransfer(int businessId, int ownerId, String email) {
        Business business = businessService.findById(businessId);
        if (business.getOwner().getId() != ownerId) {
            throw new AccessDeniedException("You cannot transfer this business");
        }

        User newOwner = findActiveUserByEmail(email);
        if (newOwner.getId() == ownerId) {
            throw new InvalidInputException("You already own this business.");
        }
        if (transferRepository.existsByBusinessIdAndStatus(businessId, TransferStatus.PENDING)) {
            throw new DataConflictException(PENDING_EXISTS);
        }

        BusinessTransfer transfer = new BusinessTransfer();
        transfer.setBusiness(business);
        transfer.setFromUser(business.getOwner());
        transfer.setToUser(newOwner);
        transfer.setCreatedAt(Instant.now());

        BusinessTransfer saved;
        try {
            saved = transferRepository.saveAndFlush(transfer);
        } catch (DataIntegrityViolationException ex) {
            // two requests for the same business at the same time: the unique index keeps only one pending
            throw new DataConflictException(PENDING_EXISTS);
        }

        log.info(
                "Business transfer id={} requested: businessId={} fromUserId={} toUserId={}",
                saved.getId(),
                businessId,
                ownerId,
                newOwner.getId());
        publish(ActionType.BUSINESS_TRANSFER_REQUESTED, ownerId, saved);
        return BusinessTransferMapper.toResponseDto(saved);
    }

    @Transactional(readOnly = true)
    public BusinessTransferResponseDto getTransfer(int transferId, int userId) {
        BusinessTransfer transfer = findTransfer(transferId);
        if (transfer.getFromUser().getId() != userId && transfer.getToUser().getId() != userId) {
            throw new AccessDeniedException("You cannot view this transfer");
        }
        return BusinessTransferMapper.toResponseDto(transfer);
    }

    @Transactional(readOnly = true)
    public List<BusinessTransferResponseDto> getPendingTransfersForUser(int userId) {
        return transferRepository.findByToUserIdAndStatus(userId, TransferStatus.PENDING).stream()
                .map(BusinessTransferMapper::toResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<BusinessTransferResponseDto> getPendingTransferForBusiness(int businessId, int userId) {
        Business business = businessService.findById(businessId);
        if (business.getOwner().getId() != userId) {
            throw new AccessDeniedException("You cannot view the transfers of this business");
        }
        return transferRepository
                .findPendingByBusinessId(businessId, TransferStatus.PENDING)
                .map(BusinessTransferMapper::toResponseDto);
    }

    @Transactional
    public BusinessTransferResponseDto acceptTransfer(int transferId, int userId) {
        BusinessTransfer transfer = findPendingTransferForReceiver(transferId, userId);

        Business business = transfer.getBusiness();
        // the owner may have changed since the request was sent
        if (business.getOwner().getId() != transfer.getFromUser().getId()) {
            throw new InvalidStateException("The business owner changed since this request was sent.");
        }

        business.setOwner(transfer.getToUser());
        transfer.getToUser().setRole(UserRole.ADMIN);
        updateFormerOwnerRole(transfer.getFromUser(), business.getId());
        resolve(transfer, TransferStatus.ACCEPTED);

        log.info("Business transfer id={} accepted: businessId={} newOwnerId={}", transferId, business.getId(), userId);
        publish(ActionType.BUSINESS_TRANSFER_ACCEPTED, userId, transfer);
        return BusinessTransferMapper.toResponseDto(transfer);
    }

    @Transactional
    public BusinessTransferResponseDto declineTransfer(int transferId, int userId) {
        BusinessTransfer transfer = findPendingTransferForReceiver(transferId, userId);
        resolve(transfer, TransferStatus.DECLINED);

        log.info("Business transfer id={} declined by userId={}", transferId, userId);
        publish(ActionType.BUSINESS_TRANSFER_DECLINED, userId, transfer);
        return BusinessTransferMapper.toResponseDto(transfer);
    }

    @Transactional
    public BusinessTransferResponseDto cancelTransfer(int transferId, int userId) {
        BusinessTransfer transfer = findTransfer(transferId);
        if (transfer.getFromUser().getId() != userId) {
            throw new AccessDeniedException("You cannot cancel this transfer");
        }
        requirePending(transfer);
        resolve(transfer, TransferStatus.CANCELLED);

        log.info("Business transfer id={} cancelled by userId={}", transferId, userId);
        publish(ActionType.BUSINESS_TRANSFER_CANCELLED, userId, transfer);
        return BusinessTransferMapper.toResponseDto(transfer);
    }

    // ADMIN means business owner: the former owner keeps it only while owning another business
    private void updateFormerOwnerRole(User formerOwner, int transferredBusinessId) {
        if (transferRepository.ownsOtherBusiness(formerOwner.getId(), transferredBusinessId)) {
            return;
        }
        formerOwner.setRole(transferRepository.isEmployee(formerOwner.getId()) ? UserRole.EMPLOYEE : UserRole.CLIENT);
    }

    private User findActiveUserByEmail(String email) {
        User user = userService.findByEmail(UserService.normalizeEmail(email));
        if (user.isDeleted()) {
            throw new EntityNotFoundException("User not found");
        }
        return user;
    }

    private BusinessTransfer findTransfer(int transferId) {
        return transferRepository
                .findWithPartiesById(transferId)
                .orElseThrow(() -> new EntityNotFoundException("Transfer request not found"));
    }

    private BusinessTransfer findPendingTransferForReceiver(int transferId, int userId) {
        BusinessTransfer transfer = findTransfer(transferId);
        if (transfer.getToUser().getId() != userId) {
            throw new AccessDeniedException("You cannot answer this transfer");
        }
        requirePending(transfer);
        return transfer;
    }

    private void requirePending(BusinessTransfer transfer) {
        if (transfer.getStatus() != TransferStatus.PENDING) {
            throw new InvalidStateException("This transfer request was already resolved.");
        }
    }

    private void resolve(BusinessTransfer transfer, TransferStatus status) {
        transfer.setStatus(status);
        transfer.setResolvedAt(Instant.now());
    }

    private void publish(ActionType type, int actorId, BusinessTransfer transfer) {
        eventPublisher.publishEvent(DomainEvent.of(type, actorId, BusinessTransferSnapshot.from(transfer)));
    }
}
