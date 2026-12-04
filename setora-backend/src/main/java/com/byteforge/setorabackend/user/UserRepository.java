package com.byteforge.setorabackend.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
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
}
