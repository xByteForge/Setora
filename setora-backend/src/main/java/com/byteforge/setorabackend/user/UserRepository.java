package com.byteforge.setorabackend.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UserRepository extends JpaRepository<User, Integer> {
    Optional<User> findByEmail(String email);

    @Query("""
    SELECT u
    FROM User u
    WHERE u.isDeleted = false
    ORDER BY u.id ASC
    """)
    List<User> findAllActive();

    @Transactional
    void deleteByEmail(String email);

    @Query("""
    SELECT u
    FROM User u
    WHERE u.isDeleted = false AND (LOCATE(:query, LOWER(CONCAT(CONCAT(u.firstName, ' '), u.lastName))) > 0 OR (u.phoneNumber IS NOT NULL AND LOCATE(:query, u.phoneNumber) > 0))
      AND NOT EXISTS (
          SELECT e.id
          FROM Employee e
          WHERE e.user = u AND e.business.id = :businessId
      )
    ORDER BY u.firstName, u.lastName, u.id
    """)
    List<User> searchEmployeeCandidates(
            @Param("businessId") int businessId, @Param("query") String query, Pageable pageable);
}
