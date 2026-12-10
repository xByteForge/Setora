package com.byteforge.setorabackend.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipientId(int recipientId, Pageable pageable);

    long countByRecipientIdAndReadFalse(int recipientId);
}
