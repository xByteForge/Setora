package com.byteforge.setorabackend.serviceItem.controller;

import com.byteforge.setorabackend.serviceItem.dtos.ServiceResponseDto;
import com.byteforge.setorabackend.serviceItem.service.ServiceItemService;
import java.util.List;
import lombok.RequiredArgsConstructor;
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
