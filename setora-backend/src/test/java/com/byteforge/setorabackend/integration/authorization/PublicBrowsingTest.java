package com.byteforge.setorabackend.integration.authorization;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.byteforge.setorabackend.integration.AbstractTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class PublicBrowsingTest extends AbstractTest {

    @Test
    void getBusinesses_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/businesses")).andExpect(status().isOk());
    }

    @Test
    void getBusinessById_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/businesses/{id}", businessId)).andExpect(status().isOk());
    }

    @Test
    void getServicesByBusinessId_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/businesses/{id}/services", businessId)).andExpect(status().isOk());
    }

    @Test
    void getEmployeesByBusinessId_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/businesses/{id}/employees", businessId)).andExpect(status().isOk());
    }

    @Test
    void getEmployeesByBusinessIdParam_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/employees").param("businessId", String.valueOf(businessId)))
                .andExpect(status().isOk());
    }

    @Test
    void getServicesByBusinessIdParam_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/services").param("businessId", String.valueOf(businessId)))
                .andExpect(status().isOk());
    }

    @Test
    void getEmployeeServices_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/employees/{id}/services", employeeId)).andExpect(status().isOk());
    }

    @Test
    void getReviews_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/reviews/{id}", businessId)).andExpect(status().isOk());
    }

    @Test
    void getReviewSummary_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/reviews/{id}/summary", businessId)).andExpect(status().isOk());
    }

    // 404 instead of 401: the endpoint is reached without a token
    @Test
    void translateReview_noTokenUnknownReview_returnsNotFound() throws Exception {
        mockMvc.perform(get("/api/reviews/{id}/translation", 999_999).param("lang", "en"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getAllCategories_noToken_returnsOk() throws Exception {
        mockMvc.perform(get("/api/businesses/categories")).andExpect(status().isOk());
    }

    @Test
    void getMyBusinesses_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/businesses/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void checkSlugAvailability_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/businesses/slug-available").param("slug", "any-slug"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getUnreviewedCompletedBookings_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/reviews/{id}/unreviewed-bookings", businessId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getAvailability_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/businesses/{id}/availability", businessId)).andExpect(status().isUnauthorized());
    }

    @Test
    void getNotifications_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void getActionHistory_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/action-history")).andExpect(status().isUnauthorized());
    }

    @Test
    void getPreferredBusinesses_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/preferred-businesses")).andExpect(status().isUnauthorized());
    }

    @Test
    void createReview_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createAppointment_noToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
