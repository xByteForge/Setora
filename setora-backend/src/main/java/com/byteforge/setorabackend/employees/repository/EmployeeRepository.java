package com.byteforge.setorabackend.employees.repository;

import com.byteforge.setorabackend.employees.model.Employee;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {
    List<Employee> findAllByActiveTrueAndServiceItems_Id(int serviceId);

    List<Employee> findByBusinessId(int businessId);

    boolean existsByUserIdAndBusinessId(int userId, int businessId); // a user can be employed at only one job

    Page<Employee> findByBusinessId(int businessId, Pageable pageable);

    Optional<Employee> findByIdAndBusinessId(int id, int businessId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select e from Employee e where e.id = :id")
    Optional<Employee> findByIdForUpdate(@Param("id") int id);

    boolean existsByServiceItemsId(int serviceItemId);

    long countByBusiness_Owner_IdAndActiveTrue(int ownerId);
}
