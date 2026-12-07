package com.byteforge.setorabackend.serviceItem;

import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/services")
@RequiredArgsConstructor
public class ServiceItemController {

    private final ServiceItemService serviceItemService;

    @GetMapping
    public ResponseEntity<List<ServiceResponseDto>> getServicesByBusinessId(@RequestParam int businessId) {
        return ResponseEntity.ok(serviceItemService.getServicesByBusinessId(businessId));
    }
}
