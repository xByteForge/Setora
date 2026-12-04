package com.byteforge.setorabackend.review;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Integer> {
    boolean existsByAppointment_Id(int appointmentId);

    @EntityGraph(attributePaths = {"user", "appointment.serviceItem.business", "appointment.employee.user"})
    Page<Review> findByAppointment_ServiceItem_Business_Id(int businessId, Pageable pageable);

    // SELECT ... FOR UPDATE on the appointment: concurrent reviews for it wait for each other
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT a FROM Appointment a WHERE a.id = :appointmentId")
    Optional<Appointment> findAppointmentByIdForUpdate(@Param("appointmentId") int appointmentId);

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.client c
        JOIN FETCH a.serviceItem s
        JOIN FETCH s.business b
        JOIN FETCH a.employee e
        JOIN FETCH e.user
        WHERE c.id = :clientId
          AND b.id = :businessId
          AND a.status = :status
          AND a.interval.end < :before
          AND NOT EXISTS (SELECT r.id FROM Review r WHERE r.appointment = a)
        ORDER BY a.interval.start DESC
    """)
    List<Appointment> findAppointmentsWithoutReview(
            @Param("clientId") int clientId,
            @Param("businessId") int businessId,
            @Param("status") AppointmentStatus status,
            @Param("before") Instant before);

    @Query("""
        SELECT r.rating, COUNT(r)
        FROM Review r
        JOIN r.appointment a
        JOIN a.serviceItem s
        WHERE s.business.id = :businessId
        GROUP BY r.rating
        """)
    List<Object[]> getReviewSummary(@Param("businessId") int businessId);
}
