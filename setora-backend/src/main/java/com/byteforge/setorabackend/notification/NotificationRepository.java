package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.review.Review;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipientId(int recipientId, Pageable pageable);

    Page<Notification> findByRecipientIdAndReadFalse(int recipientId, Pageable pageable);

    long countByRecipientIdAndReadFalse(int recipientId);

    // everyone involved in the appointment is fetched, so they can be read outside a transaction
    @Query("""
            select a from Appointment a
            left join fetch a.client
            join fetch a.employee e
            join fetch e.user
            join fetch a.serviceItem s
            join fetch s.business b
            join fetch b.owner
            where a.id = :id
            """)
    Optional<Appointment> findAppointmentWithParties(@Param("id") int id);

    @Query("""
            select r from Review r
            join fetch r.appointment a
            join fetch a.employee e
            join fetch e.user
            join fetch a.serviceItem s
            join fetch s.business b
            join fetch b.owner
            where r.id = :id
            """)
    Optional<Review> findReviewWithParties(@Param("id") int id);
}
