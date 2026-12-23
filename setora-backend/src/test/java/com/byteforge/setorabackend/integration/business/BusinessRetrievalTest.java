package com.byteforge.setorabackend.integration.business;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BusinessRetrievalTest extends AbstractTest {

    private static final String URL = "/api/businesses";

    private int emptyBusinessId;

    @BeforeAll
    void setUpEmptyBusinessFixture() {
        emptyBusinessId = createBusinessWithoutRelations();
    }

    @Test
    void shouldReturnBusinessById() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(businessId));
    }

    @Test
    void shouldReturnNotFoundWhenBusinessDoesNotExist() throws Exception {
        mockMvc.perform(authed(get(URL + "/999999999"))).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"asd", "1.5", "-1"})
    void shouldRejectInvalidBusinessId(String businessId) throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnBusinessServices() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/services")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(serviceId));
    }

    @Test
    void shouldReturnEmptyServicesWhenBusinessHasNoServices() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + emptyBusinessId + "/services")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void shouldReturnBusinessEmployees() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + businessId + "/employees")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(employeeId));
    }

    @Test
    void shouldReturnEmptyEmployeesWhenBusinessHasNoEmployees() throws Exception {
        mockMvc.perform(authed(get(URL + "/" + emptyBusinessId + "/employees")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void shouldReturnBusinesses() throws Exception {
        mockMvc.perform(authed(get(URL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void shouldReturnBusinessesWithCustomPagination() throws Exception {
        mockMvc.perform(authed(get(URL).param("page", "0").param("size", "5")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.content", hasSize(lessThanOrEqualTo(5))));
    }

    @Test
    void shouldFilterBusinessesByOwnerId() throws Exception {
        mockMvc.perform(authed(get(URL).param("ownerId", String.valueOf(admin.id()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldFilterBusinessesByText() throws Exception {
        mockMvc.perform(authed(get(URL).param("text", "Business Retrieval Test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldFilterBusinessesByMinimumPrice() throws Exception {
        mockMvc.perform(authed(get(URL).param("minPrice", "20")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldFilterBusinessesByMaximumPrice() throws Exception {
        mockMvc.perform(authed(get(URL).param("maxPrice", "30")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldSortBusinessesByNameAscending() throws Exception {
        mockMvc.perform(authed(get(URL).param("sortBy", "NAME_ASC")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldSortBusinessesByNameDescending() throws Exception {
        mockMvc.perform(authed(get(URL).param("sortBy", "NAME_DESC")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldSortBusinessesByPriceAscending() throws Exception {
        mockMvc.perform(authed(get(URL).param("sortBy", "PRICE_ASC")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldSortBusinessesByPriceDescending() throws Exception {
        mockMvc.perform(authed(get(URL).param("sortBy", "PRICE_DESC")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldSortBusinessesByNewest() throws Exception {
        mockMvc.perform(authed(get(URL).param("sortBy", "NEWEST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldSortBusinessesByOldest() throws Exception {
        mockMvc.perform(authed(get(URL).param("sortBy", "OLDEST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldReturnAllBusinesses() throws Exception {
        mockMvc.perform(authed(get(URL + "/all")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void shouldReturnAllBusinessesWithCustomPagination() throws Exception {
        mockMvc.perform(authed(get(URL + "/all").param("page", "1").param("size", "5")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(5));
    }

    @Test
    void shouldCountBusinesses() throws Exception {
        mockMvc.perform(authed(get(URL + "/count")))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesRegex("\\d+")));
    }

    @Test
    void shouldCountBusinessesByOwnerId() throws Exception {
        mockMvc.perform(authed(get(URL + "/count").param("ownerId", String.valueOf(admin.id()))))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesRegex("\\d+")));
    }

    @Test
    void shouldReturnAvailableLocations() throws Exception {
        mockMvc.perform(authed(get(URL + "/locations")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @ParameterizedTest
    @ValueSource(strings = {"INVALID", "price_asc", "123"})
    void shouldRejectInvalidSortBy(String sortBy) throws Exception {
        mockMvc.perform(authed(get(URL).param("sortBy", sortBy))).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "-10"})
    void shouldRejectNegativePage(String page) throws Exception {
        mockMvc.perform(authed(get(URL).param("page", page))).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "51", "100"})
    void shouldRejectInvalidPageSize(String size) throws Exception {
        mockMvc.perform(authed(get(URL).param("size", size))).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "-10.50"})
    void shouldRejectNegativeMinimumPrice(String minPrice) throws Exception {
        mockMvc.perform(authed(get(URL).param("minPrice", minPrice))).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "-10.50"})
    void shouldRejectNegativeMaximumPrice(String maxPrice) throws Exception {
        mockMvc.perform(authed(get(URL).param("maxPrice", maxPrice))).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectWhenMinimumPriceIsGreaterThanMaximumPrice() throws Exception {
        mockMvc.perform(authed(get(URL).param("minPrice", "100").param("maxPrice", "50")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectWhenTimeFromIsAfterTimeTo() throws Exception {
        mockMvc.perform(authed(get(URL).param("timeFrom", "15:00").param("timeTo", "10:00")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidDateFormat() throws Exception {
        mockMvc.perform(authed(get(URL).param("date", "02-12-2026"))).andExpect(status().isBadRequest());
    }
}
