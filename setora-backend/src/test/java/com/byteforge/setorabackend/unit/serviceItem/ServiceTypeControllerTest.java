package com.byteforge.setorabackend.serviceItem;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.byteforge.setorabackend.serviceItem.controller.ServiceTypeController;
import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
import com.byteforge.setorabackend.serviceItem.service.ServiceTypeService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class ServiceTypeControllerTest {

    @Mock
    private ServiceTypeService serviceTypeService;

    @InjectMocks
    private ServiceTypeController serviceTypeController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(serviceTypeController).build();
    }

    @Test
    void returnsAllServiceTypesWithoutCategoryFilter() throws Exception {
        ServiceTypeDto dto = new ServiceTypeDto(1, "Haircut", 5);
        when(serviceTypeService.getServiceTypes(null, false)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/services/types").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Haircut"))
                .andExpect(jsonPath("$[0].categoryId").value(5));

        verify(serviceTypeService).getServiceTypes(null, false);
    }

    @Test
    void returnsServiceTypesFilteredByCategory() throws Exception {
        int categoryId = 5;
        ServiceTypeDto dto = new ServiceTypeDto(2, "Beard Trim", categoryId);
        when(serviceTypeService.getServiceTypes(categoryId, false)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/services/types")
                        .param("categoryId", String.valueOf(categoryId))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].name").value("Beard Trim"))
                .andExpect(jsonPath("$[0].categoryId").value(categoryId));

        verify(serviceTypeService).getServiceTypes(categoryId, false);
    }

    @Test
    void returnsOnlyUsedServiceTypesWhenRequested() throws Exception {
        ServiceTypeDto dto = new ServiceTypeDto(3, "Massage", 2);
        when(serviceTypeService.getServiceTypes(null, true)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/services/types").param("onlyUsed", "true").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].name").value("Massage"));

        verify(serviceTypeService).getServiceTypes(null, true);
    }
}
