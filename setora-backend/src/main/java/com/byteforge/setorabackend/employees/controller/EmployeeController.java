package com.byteforge.setorabackend.employees.controller;

import com.byteforge.setorabackend.employees.model.AvailabilityDtos.*;
import com.byteforge.setorabackend.employees.model.EmployeeResponseDto;
import com.byteforge.setorabackend.employees.service.EmployeeService;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {
    private final EmployeeService employeeService;

    @GetMapping
    public ResponseEntity<List<EmployeeResponseDto>> getEmployeesByBusinessId(@RequestParam int businessId) {
        return ResponseEntity.ok(employeeService.getEmployeesByBusinessId(businessId));
    }

    @GetMapping("/{employeeId}/working-hours")
    public WorkingHours getWorkingHours(@PathVariable("employeeId") int employeeId) {
        return employeeService.getWorkingHours(employeeId);
    }

    @GetMapping("/{employeeId}/services")
    public ResponseEntity<List<ServiceResponseDto>> getEmployeeServices(@PathVariable("employeeId") int employeeId) {
        return ResponseEntity.ok(employeeService.getServicesByEmployeeId(employeeId));
    }

    // use ?date=2026-11-20 or ?from=2026-11-16&to=2026-11-22
    @GetMapping("/{employeeId}/unavailable-slots?")
    public UnavailableSlots getUnavailableSlots(
            @PathVariable("employeeId") int employeeId,
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate date,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return employeeService.getUnavailableSlots(employeeId, date, from, to);
    }

    @PostMapping("/{employeeId}/unavailable-slots")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateSlotResponse createUnavailableSlot(
            @PathVariable("employeeId") int employeeId,
            @RequestBody UnavailableSlotRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        int userId = Integer.parseInt(jwt.getSubject());
        return employeeService.createUnavailableSlot(employeeId, request, userId);
    }

    @DeleteMapping("/{employeeId}/unavailable-slots/{slotId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUnavailableSlot(@PathVariable("employeeId") int employeeId, @PathVariable("slotId") int slotId) {
        employeeService.deleteUnavailableSlot(employeeId, slotId);
    }
}
