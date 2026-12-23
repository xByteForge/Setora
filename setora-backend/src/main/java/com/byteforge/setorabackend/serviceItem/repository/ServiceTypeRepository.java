package com.byteforge.setorabackend.serviceItem.repository;

import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServiceTypeRepository extends JpaRepository<ServiceType, Integer> {
    List<ServiceType> findByCategoryId(int categoryId, Sort sort);

    Optional<ServiceType> findByNameIgnoreCase(String name);

    @Query("""
            SELECT st FROM ServiceType st
            WHERE EXISTS (
                SELECT 1 FROM ServiceItem s
                WHERE s.serviceType = st AND s.active = true
            )
            """)
    List<ServiceType> findUsedServiceTypes(Sort sort);

    @Query("""
            SELECT st FROM ServiceType st
            WHERE st.category.id = :categoryId
              AND EXISTS (
                  SELECT 1 FROM ServiceItem s
                  WHERE s.serviceType = st AND s.active = true
              )
            """)
    List<ServiceType> findUsedServiceTypesByCategoryId(@Param("categoryId") int categoryId, Sort sort);
}
