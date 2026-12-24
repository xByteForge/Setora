package com.byteforge.setorabackend.business.controller;

import com.byteforge.setorabackend.business.dtos.*;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.employees.model.*;
import com.byteforge.setorabackend.employees.service.EmployeeService;
import com.byteforge.setorabackend.serviceItem.dtos.SaveServiceRequestDto;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.service.ServiceItemService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/businesses")
@RequiredArgsConstructor
public class BusinessController {

    private final BusinessService businessService;
    private final ServiceItemService serviceItemService;
    private final EmployeeService employeeService;

    @GetMapping("/{businessId}")
    public ResponseEntity<BusinessDetailedResponseDto> getBusinessById(@PathVariable int businessId) {
        return ResponseEntity.ok(businessService.getBusinessById(businessId));
    }

    @GetMapping("/{businessId}/services")
    public ResponseEntity<List<ServiceResponseDto>> getServicesByBusinessId(@PathVariable int businessId) {
        return ResponseEntity.ok(serviceItemService.getServicesByBusinessId(businessId));
    }

    @GetMapping("/{businessId}/employees")
    public ResponseEntity<List<EmployeeResponseDto>> getEmployeesByBusinessId(@PathVariable int businessId) {
        return ResponseEntity.ok(employeeService.getEmployeesByBusinessId(businessId));
    }

    @GetMapping
    public ResponseEntity<Page<BusinessResponseDto>> getBusinesses(
            @Valid @ModelAttribute BusinessFilterCriteria criteria,
            @RequestParam(required = false, defaultValue = "NEWEST") BusinessSortBy sortBy,
            @Valid @ModelAttribute PaginationParams pageParams) {
        return ResponseEntity.ok(businessService.getBusinesses(criteria, sortBy, pageParams));
    }

    @GetMapping("/all")
    public ResponseEntity<Page<BusinessResponseDto>> getAllBusinesses(
            @Valid @ModelAttribute PaginationParams pageParams) {
        return ResponseEntity.ok(businessService.getAllBusinesses(pageParams));
    }

    @GetMapping("/count")
    public ResponseEntity<Long> countBusinesses(@ModelAttribute BusinessFilterCriteria filter) {
        return ResponseEntity.ok(businessService.countBusinesses(filter));
    }

    @GetMapping("/locations")
    public List<String> getLocations() {
        return businessService.getAvailableLocations();
    }

    @GetMapping("/slug-available")
    public ResponseEntity<@NonNull SlugAvailabilityResponseDto> checkSlugAvailability(
            @RequestParam("slug") String slug) {
        return ResponseEntity.ok(businessService.isSlugAvailable(slug));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<@NonNull BusinessDetailedResponseDto> createBusiness(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestPart("data") CreateBusinessRequestDto request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {
        int ownerId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
        BusinessDetailedResponseDto created = businessService.createBusiness(ownerId, request, photos);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity.created(location).body(created);
    }

    @PutMapping(value = "/{businessId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<@NonNull BusinessDetailedResponseDto> updateBusiness(
            @PathVariable int businessId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestPart("data") UpdateBusinessRequestDto request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {
        int ownerId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
        return ResponseEntity.ok(businessService.updateBusiness(businessId, ownerId, request, photos));
    }

    @DeleteMapping("/{businessId}")
    public ResponseEntity<Void> deleteBusiness(
            @PathVariable int businessId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody DeleteBusinessRequestDto request) {
        int ownerId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
        businessService.deleteBusiness(businessId, ownerId, request.currentPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<Page<BusinessResponseDto>> getMyBusinesses(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "NEWEST") BusinessSortBy sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "6") int size) {
        int ownerId = Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
        BusinessFilterCriteria criteria = BusinessFilterCriteria.forOwner(ownerId);
        Page<BusinessResponseDto> result =
                businessService.getBusinesses(criteria, sortBy, new PaginationParams(page, size));

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{businessId}/services/page")
    public ResponseEntity<Page<ServiceResponseDto>> getPaginatedServices(
            @PathVariable int businessId, @Valid @ModelAttribute PaginationParams pageParams) {
        return ResponseEntity.ok(serviceItemService.getServiceByBusinessIdPaginated(businessId, pageParams));
    }

    @GetMapping("/{businessId}/services/{serviceId}")
    public ResponseEntity<ServiceResponseDto> getServiceById(
            @PathVariable int businessId, @PathVariable int serviceId) {
        return ResponseEntity.ok(serviceItemService.getServiceByBusinessId(businessId, serviceId));
    }

    @PostMapping("/{businessId}/services")
    public ResponseEntity<ServiceResponseDto> createService(
            @PathVariable int businessId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SaveServiceRequestDto request) {

        int userId = Integer.parseInt(jwt.getSubject());
        ServiceResponseDto response = serviceItemService.createService(businessId, userId, request);

        return ResponseEntity.created(URI.create("/api/businesses/" + businessId + "/services/" + response.id()))
                .body(response);
    }

    @PutMapping("/{businessId}/services/{serviceId}")
    public ResponseEntity<ServiceResponseDto> updateService(
            @PathVariable int businessId,
            @PathVariable int serviceId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SaveServiceRequestDto request) {

        int userId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(serviceItemService.updateService(businessId, serviceId, userId, request));
    }

    @DeleteMapping("/{businessId}/services/{serviceId}")
    public ResponseEntity<Void> deleteService(
            @PathVariable int businessId, @PathVariable int serviceId, @AuthenticationPrincipal Jwt jwt) {

        int userId = Integer.parseInt(jwt.getSubject());
        serviceItemService.deleteService(businessId, serviceId, userId);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{businessId}/employees/page")
    public ResponseEntity<Page<EmployeeResponseDto>> getPaginatedEmployees(
            @PathVariable int businessId, @Valid @ModelAttribute PaginationParams pageParams) {
        return ResponseEntity.ok(employeeService.getEmployeesByBusinessIdPaginated(businessId, pageParams));
    }

    @GetMapping("/{businessId}/employees/{employeeId}")
    public ResponseEntity<EmployeeResponseDto> getEmployeeById(
            @PathVariable int businessId, @PathVariable int employeeId) {
        return ResponseEntity.ok(employeeService.getEmployeeByBusinessId(businessId, employeeId));
    }

    @PostMapping("/{businessId}/employees")
    public ResponseEntity<EmployeeResponseDto> createEmployee(
            @PathVariable int businessId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateEmployeeRequestDto request) {

        int userId = Integer.parseInt(jwt.getSubject());
        EmployeeResponseDto response = employeeService.createEmployee(businessId, userId, request);

        return ResponseEntity.created(URI.create("/api/businesses/" + businessId + "/employees/" + response.id()))
                .body(response);
    }

    @PutMapping("/{businessId}/employees/{employeeId}")
    public ResponseEntity<EmployeeResponseDto> updateEmployee(
            @PathVariable int businessId,
            @PathVariable int employeeId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateEmployeeRequestDto request) {

        int userId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(employeeService.updateEmployee(businessId, employeeId, userId, request));
    }

    @DeleteMapping("/{businessId}/employees/{employeeId}")
    public ResponseEntity<Void> deleteEmployee(
            @PathVariable int businessId, @PathVariable int employeeId, @AuthenticationPrincipal Jwt jwt) {

        int userId = Integer.parseInt(jwt.getSubject());
        employeeService.deleteEmployee(businessId, employeeId, userId);

        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{businessId}/employees/{employeeId}/services")
    public ResponseEntity<EmployeeResponseDto> updateEmployeeServices(
            @PathVariable int businessId,
            @PathVariable int employeeId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody UpdateEmployeeServicesRequestDto request) {

        int userId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(employeeService.updateEmployeeServices(businessId, employeeId, userId, request));
    }

    @GetMapping("/{businessId}/employee-candidates")
    public ResponseEntity<List<EmployeeCandidateResponseDto>> searchEmployeeCandidates(
            @PathVariable int businessId, @AuthenticationPrincipal Jwt jwt, @RequestParam("q") String query) {
        int currentUserId = Integer.parseInt(jwt.getSubject());

        return ResponseEntity.ok(employeeService.searchEmployeeCandidates(businessId, currentUserId, query));
    }
}
