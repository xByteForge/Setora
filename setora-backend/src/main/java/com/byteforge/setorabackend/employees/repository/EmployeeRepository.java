package com.byteforge.setorabackend.employees.repository;

import com.byteforge.setorabackend.employees.model.Employee;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {
    List<Employee> findByBusinessId(int businessId);
    boolean existsByServiceItems_Id(int serviceId); // for cascade check
    Page<Employee> findByBusinessId(int businessId, Pageable pageable);
    Optional<Employee> findByIdAndBusinessId(int id, int businessId);
}
