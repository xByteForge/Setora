package com.byteforge.setorabackend.employees.model;

import java.util.List;

public record UpdateEmployeeServicesRequestDto(List<Integer> serviceIds) {
}
