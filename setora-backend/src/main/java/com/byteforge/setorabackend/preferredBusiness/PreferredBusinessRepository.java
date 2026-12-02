package com.byteforge.setorabackend.preferredBusiness;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PreferredBusinessRepository extends JpaRepository<PreferredBusiness, Integer> {

    boolean existsByUser_IdAndBusiness_Id(int userId, int businessId);

    Optional<PreferredBusiness> findByUser_IdAndBusiness_Id(int userId, int businessId);

    @EntityGraph(attributePaths = {"business", "business.owner", "business.category"})
    List<PreferredBusiness> findByUser_IdOrderByIdDesc(int userId);
}
