package com.byteforge.setorabackend.serviceItem.repository;

import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceItemRepository extends JpaRepository<ServiceItem, Integer> {
    List<ServiceItem> findByBusinessId(int businessId);

    Page<ServiceItem> findByBusinessId(int businessId, Pageable pageable);

    Optional<ServiceItem> findByIdAndBusinessId(
            int id, int businessId); // service can only be retrieved through its own business

    long countByBusiness_Owner_IdAndActiveTrue(int ownerId);
}
