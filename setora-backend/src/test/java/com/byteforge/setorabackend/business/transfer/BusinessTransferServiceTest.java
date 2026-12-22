package com.byteforge.setorabackend.business.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class BusinessTransferServiceTest {

    private static final int BUSINESS_ID = 10;
    private static final int TRANSFER_ID = 7;
    private static final int OWNER_ID = 1;
    private static final int RECEIVER_ID = 2;
    private static final int OTHER_USER_ID = 3;
    private static final String RECEIVER_EMAIL = "receiver@example.com";

    @Mock
    private BusinessTransferRepository transferRepository;

    @Mock
    private BusinessService businessService;

    @Mock
    private UserService userService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private BusinessTransferService transferService;

    private User owner;
    private User receiver;
    private Business business;

    @BeforeEach
    void setUp() {
        owner = user(OWNER_ID, "owner@example.com");
        receiver = user(RECEIVER_ID, RECEIVER_EMAIL);

        business = new Business();
        business.setId(BUSINESS_ID);
        business.setName("Studio Test");
        business.setOwner(owner);
    }

    // region requestTransfer

    @Test
    void requestTransfer_validRequest_returnsPendingTransfer() {
        stubValidRequest();

        BusinessTransferResponseDto result = transferService.requestTransfer(BUSINESS_ID, OWNER_ID, RECEIVER_EMAIL);

        assertThat(result.status()).isEqualTo(TransferStatus.PENDING);
        assertThat(result.fromUserId()).isEqualTo(OWNER_ID);
        assertThat(result.toUserId()).isEqualTo(RECEIVER_ID);
    }

    @Test
    void requestTransfer_validRequest_publishesRequestedEventByOwner() {
        stubValidRequest();

        transferService.requestTransfer(BUSINESS_ID, OWNER_ID, RECEIVER_EMAIL);

        DomainEvent event = capturePublishedEvent();
        assertThat(event.type()).isEqualTo(ActionType.BUSINESS_TRANSFER_REQUESTED);
        assertThat(event.actorId()).isEqualTo(OWNER_ID);
        assertThat(event.payload()).isInstanceOf(BusinessTransferSnapshot.class);
    }

    @Test
    void requestTransfer_emailWithSpacesAndCapitals_looksUpNormalizedEmail() {
        stubValidRequest();

        transferService.requestTransfer(BUSINESS_ID, OWNER_ID, "  Receiver@Example.com ");

        verify(userService).findByEmail(RECEIVER_EMAIL);
    }

    @Test
    void requestTransfer_notOwner_throwsAccessDeniedException() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);

        assertThatThrownBy(() -> transferService.requestTransfer(BUSINESS_ID, OTHER_USER_ID, RECEIVER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void requestTransfer_userNotFound_throwsEntityNotFoundException() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(userService.findByEmail(RECEIVER_EMAIL)).thenThrow(new EntityNotFoundException("User not found"));

        assertThatThrownBy(() -> transferService.requestTransfer(BUSINESS_ID, OWNER_ID, RECEIVER_EMAIL))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void requestTransfer_deletedUser_throwsEntityNotFoundException() {
        receiver.setDeleted(true);
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(userService.findByEmail(RECEIVER_EMAIL)).thenReturn(receiver);

        assertThatThrownBy(() -> transferService.requestTransfer(BUSINESS_ID, OWNER_ID, RECEIVER_EMAIL))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void requestTransfer_toSelf_throwsInvalidInputException() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(userService.findByEmail("owner@example.com")).thenReturn(owner);

        assertThatThrownBy(() -> transferService.requestTransfer(BUSINESS_ID, OWNER_ID, "owner@example.com"))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void requestTransfer_pendingTransferExists_throwsDataConflictException() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(userService.findByEmail(RECEIVER_EMAIL)).thenReturn(receiver);
        when(transferRepository.existsByBusinessIdAndStatus(BUSINESS_ID, TransferStatus.PENDING))
                .thenReturn(true);

        assertThatThrownBy(() -> transferService.requestTransfer(BUSINESS_ID, OWNER_ID, RECEIVER_EMAIL))
                .isInstanceOf(DataConflictException.class);
    }

    @Test
    void requestTransfer_concurrentPendingInsert_throwsDataConflictException() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(userService.findByEmail(RECEIVER_EMAIL)).thenReturn(receiver);
        when(transferRepository.saveAndFlush(any(BusinessTransfer.class)))
                .thenThrow(new DataIntegrityViolationException("uk_business_transfers_pending"));

        assertThatThrownBy(() -> transferService.requestTransfer(BUSINESS_ID, OWNER_ID, RECEIVER_EMAIL))
                .isInstanceOf(DataConflictException.class);
    }

    @Test
    void requestTransfer_rejected_publishesNoEvent() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);

        assertThatThrownBy(() -> transferService.requestTransfer(BUSINESS_ID, OTHER_USER_ID, RECEIVER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    // endregion

    // region getTransfer

    @Test
    void getTransfer_receiver_returnsTransfer() {
        stubTransfer(pendingTransfer());

        BusinessTransferResponseDto result = transferService.getTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(result.id()).isEqualTo(TRANSFER_ID);
    }

    @Test
    void getTransfer_sender_returnsTransfer() {
        stubTransfer(pendingTransfer());

        BusinessTransferResponseDto result = transferService.getTransfer(TRANSFER_ID, OWNER_ID);

        assertThat(result.businessName()).isEqualTo("Studio Test");
    }

    @Test
    void getTransfer_otherUser_throwsAccessDeniedException() {
        stubTransfer(pendingTransfer());

        assertThatThrownBy(() -> transferService.getTransfer(TRANSFER_ID, OTHER_USER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getTransfer_transferNotFound_throwsEntityNotFoundException() {
        when(transferRepository.findWithPartiesById(TRANSFER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transferService.getTransfer(TRANSFER_ID, RECEIVER_ID))
                .isInstanceOf(EntityNotFoundException.class);
    }

    // endregion

    // region getPendingTransfersForUser

    @Test
    void getPendingTransfersForUser_pendingTransfers_returnsThem() {
        when(transferRepository.findByToUserIdAndStatus(RECEIVER_ID, TransferStatus.PENDING))
                .thenReturn(List.of(pendingTransfer()));

        List<BusinessTransferResponseDto> result = transferService.getPendingTransfersForUser(RECEIVER_ID);

        assertThat(result).extracting(BusinessTransferResponseDto::id).containsExactly(TRANSFER_ID);
    }

    @Test
    void getPendingTransfersForUser_noTransfers_returnsEmptyList() {
        when(transferRepository.findByToUserIdAndStatus(RECEIVER_ID, TransferStatus.PENDING))
                .thenReturn(List.of());

        assertThat(transferService.getPendingTransfersForUser(RECEIVER_ID)).isEmpty();
    }

    // endregion

    // region getPendingTransferForBusiness

    @Test
    void getPendingTransferForBusiness_pendingExists_returnsTransfer() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(transferRepository.findPendingByBusinessId(BUSINESS_ID, TransferStatus.PENDING))
                .thenReturn(Optional.of(pendingTransfer()));

        Optional<BusinessTransferResponseDto> result =
                transferService.getPendingTransferForBusiness(BUSINESS_ID, OWNER_ID);

        assertThat(result).map(BusinessTransferResponseDto::id).contains(TRANSFER_ID);
    }

    @Test
    void getPendingTransferForBusiness_noPending_returnsEmpty() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(transferRepository.findPendingByBusinessId(BUSINESS_ID, TransferStatus.PENDING))
                .thenReturn(Optional.empty());

        assertThat(transferService.getPendingTransferForBusiness(BUSINESS_ID, OWNER_ID))
                .isEmpty();
    }

    @Test
    void getPendingTransferForBusiness_notOwner_throwsAccessDeniedException() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);

        assertThatThrownBy(() -> transferService.getPendingTransferForBusiness(BUSINESS_ID, OTHER_USER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    // endregion

    // region acceptTransfer

    @Test
    void acceptTransfer_receiver_changesBusinessOwner() {
        stubTransfer(pendingTransfer());

        transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(business.getOwner()).isSameAs(receiver);
    }

    @Test
    void acceptTransfer_receiver_makesReceiverAdmin() {
        stubTransfer(pendingTransfer());

        transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(receiver.getRole()).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void acceptTransfer_formerOwnerOwnsOtherBusiness_keepsAdminRole() {
        owner.setRole(UserRole.ADMIN);
        stubTransfer(pendingTransfer());
        when(transferRepository.ownsOtherBusiness(OWNER_ID, BUSINESS_ID)).thenReturn(true);

        transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(owner.getRole()).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void acceptTransfer_formerOwnerIsEmployee_becomesEmployee() {
        owner.setRole(UserRole.ADMIN);
        stubTransfer(pendingTransfer());
        when(transferRepository.isEmployee(OWNER_ID)).thenReturn(true);

        transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(owner.getRole()).isEqualTo(UserRole.EMPLOYEE);
    }

    @Test
    void acceptTransfer_formerOwnerWithoutBusinessOrJob_becomesClient() {
        owner.setRole(UserRole.ADMIN);
        stubTransfer(pendingTransfer());

        transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(owner.getRole()).isEqualTo(UserRole.CLIENT);
    }

    @Test
    void acceptTransfer_receiver_marksTransferAccepted() {
        stubTransfer(pendingTransfer());

        BusinessTransferResponseDto result = transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(result.status()).isEqualTo(TransferStatus.ACCEPTED);
        assertThat(result.resolvedAt()).isNotNull();
    }

    @Test
    void acceptTransfer_receiver_publishesAcceptedEventByReceiver() {
        stubTransfer(pendingTransfer());

        transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID);

        DomainEvent event = capturePublishedEvent();
        assertThat(event.type()).isEqualTo(ActionType.BUSINESS_TRANSFER_ACCEPTED);
        assertThat(event.actorId()).isEqualTo(RECEIVER_ID);
    }

    @Test
    void acceptTransfer_notReceiver_throwsAccessDeniedException() {
        stubTransfer(pendingTransfer());

        assertThatThrownBy(() -> transferService.acceptTransfer(TRANSFER_ID, OWNER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void acceptTransfer_alreadyResolved_throwsInvalidStateException() {
        BusinessTransfer transfer = pendingTransfer();
        transfer.setStatus(TransferStatus.DECLINED);
        stubTransfer(transfer);

        assertThatThrownBy(() -> transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID))
                .isInstanceOf(InvalidStateException.class);
    }

    @Test
    void acceptTransfer_ownerChangedSinceRequest_throwsInvalidStateException() {
        stubTransfer(pendingTransfer());
        business.setOwner(user(OTHER_USER_ID, "other@example.com"));

        assertThatThrownBy(() -> transferService.acceptTransfer(TRANSFER_ID, RECEIVER_ID))
                .isInstanceOf(InvalidStateException.class);
    }

    // endregion

    // region declineTransfer

    @Test
    void declineTransfer_receiver_keepsRoles() {
        owner.setRole(UserRole.ADMIN);
        stubTransfer(pendingTransfer());

        transferService.declineTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(owner.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(receiver.getRole()).isEqualTo(UserRole.CLIENT);
    }

    @Test
    void declineTransfer_receiver_keepsBusinessOwner() {
        stubTransfer(pendingTransfer());

        transferService.declineTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(business.getOwner()).isSameAs(owner);
    }

    @Test
    void declineTransfer_receiver_marksTransferDeclined() {
        stubTransfer(pendingTransfer());

        BusinessTransferResponseDto result = transferService.declineTransfer(TRANSFER_ID, RECEIVER_ID);

        assertThat(result.status()).isEqualTo(TransferStatus.DECLINED);
    }

    @Test
    void declineTransfer_receiver_publishesDeclinedEventByReceiver() {
        stubTransfer(pendingTransfer());

        transferService.declineTransfer(TRANSFER_ID, RECEIVER_ID);

        DomainEvent event = capturePublishedEvent();
        assertThat(event.type()).isEqualTo(ActionType.BUSINESS_TRANSFER_DECLINED);
        assertThat(event.actorId()).isEqualTo(RECEIVER_ID);
    }

    @Test
    void declineTransfer_notReceiver_throwsAccessDeniedException() {
        stubTransfer(pendingTransfer());

        assertThatThrownBy(() -> transferService.declineTransfer(TRANSFER_ID, OTHER_USER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void declineTransfer_alreadyResolved_throwsInvalidStateException() {
        BusinessTransfer transfer = pendingTransfer();
        transfer.setStatus(TransferStatus.CANCELLED);
        stubTransfer(transfer);

        assertThatThrownBy(() -> transferService.declineTransfer(TRANSFER_ID, RECEIVER_ID))
                .isInstanceOf(InvalidStateException.class);
    }

    // endregion

    // region cancelTransfer

    @Test
    void cancelTransfer_sender_marksTransferCancelled() {
        stubTransfer(pendingTransfer());

        BusinessTransferResponseDto result = transferService.cancelTransfer(TRANSFER_ID, OWNER_ID);

        assertThat(result.status()).isEqualTo(TransferStatus.CANCELLED);
    }

    @Test
    void cancelTransfer_sender_publishesCancelledEventBySender() {
        stubTransfer(pendingTransfer());

        transferService.cancelTransfer(TRANSFER_ID, OWNER_ID);

        DomainEvent event = capturePublishedEvent();
        assertThat(event.type()).isEqualTo(ActionType.BUSINESS_TRANSFER_CANCELLED);
        assertThat(event.actorId()).isEqualTo(OWNER_ID);
    }

    @Test
    void cancelTransfer_receiver_throwsAccessDeniedException() {
        stubTransfer(pendingTransfer());

        assertThatThrownBy(() -> transferService.cancelTransfer(TRANSFER_ID, RECEIVER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void cancelTransfer_alreadyResolved_throwsInvalidStateException() {
        BusinessTransfer transfer = pendingTransfer();
        transfer.setStatus(TransferStatus.ACCEPTED);
        stubTransfer(transfer);

        assertThatThrownBy(() -> transferService.cancelTransfer(TRANSFER_ID, OWNER_ID))
                .isInstanceOf(InvalidStateException.class);
    }

    // endregion

    private void stubValidRequest() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(userService.findByEmail(RECEIVER_EMAIL)).thenReturn(receiver);
        when(transferRepository.saveAndFlush(any(BusinessTransfer.class))).thenAnswer(invocation -> {
            BusinessTransfer transfer = invocation.getArgument(0);
            transfer.setId(TRANSFER_ID);
            return transfer;
        });
    }

    private void stubTransfer(BusinessTransfer transfer) {
        when(transferRepository.findWithPartiesById(TRANSFER_ID)).thenReturn(Optional.of(transfer));
    }

    private BusinessTransfer pendingTransfer() {
        BusinessTransfer transfer = new BusinessTransfer();
        transfer.setId(TRANSFER_ID);
        transfer.setBusiness(business);
        transfer.setFromUser(owner);
        transfer.setToUser(receiver);
        transfer.setStatus(TransferStatus.PENDING);
        transfer.setCreatedAt(Instant.now());
        return transfer;
    }

    private DomainEvent capturePublishedEvent() {
        ArgumentCaptor<DomainEvent> captor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        return captor.getValue();
    }

    private static User user(int id, String email) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setFirstName("First" + id);
        user.setLastName("Last" + id);
        return user;
    }
}
