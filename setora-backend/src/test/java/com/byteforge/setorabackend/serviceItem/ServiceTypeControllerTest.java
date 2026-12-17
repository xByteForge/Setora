package com.byteforge.setorabackend.serviceItem;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.byteforge.setorabackend.serviceItem.dtos.ServiceTypeDto;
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
        when(serviceTypeService.getServiceTypes(null)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/services/types").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Haircut"))
                .andExpect(jsonPath("$[0].categoryId").value(5));

        verify(serviceTypeService).getServiceTypes(null);
    }

    @Test
    void returnsServiceTypesFilteredByCategory() throws Exception {
        int categoryId = 5;
        ServiceTypeDto dto = new ServiceTypeDto(2, "Beard Trim", categoryId);
        when(serviceTypeService.getServiceTypes(categoryId)).thenReturn(List.of(dto));

        mockMvc.perform(get("/api/services/types")
                        .param("categoryId", String.valueOf(categoryId))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].name").value("Beard Trim"))
                .andExpect(jsonPath("$[0].categoryId").value(categoryId));

        verify(serviceTypeService).getServiceTypes(categoryId);
    }
}
