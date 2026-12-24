package com.staffapp.housekeeping.tenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staffapp.housekeeping.DemoData;
import com.staffapp.housekeeping.TestJwtFactory;
import com.staffapp.housekeeping.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TenantFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Rejects a staff member targeting another establishment with 403")
    void rejectsStaffTargetingAnotherEstablishment() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .header(HttpHeaders.AUTHORIZATION, bearer("alice"))
                        .header(TenantFilter.ESTABLISHMENT_HEADER, DemoData.ESTABLISHMENT_B))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Rejects a manager targeting another establishment with 403")
    void rejectsManagerTargetingAnotherEstablishment() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .header(HttpHeaders.AUTHORIZATION, bearer("marc"))
                        .header(TenantFilter.ESTABLISHMENT_HEADER, DemoData.ESTABLISHMENT_B))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("Accepts a header matching the token establishment and returns only its rooms")
    void acceptsMatchingHeader() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .header(HttpHeaders.AUTHORIZATION, bearer("nina"))
                        .header(TenantFilter.ESTABLISHMENT_HEADER, DemoData.ESTABLISHMENT_B))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].number").value("B01"));
    }

    @Test
    @DisplayName("Rejects a request without the establishment header with 400")
    void rejectsMissingHeader() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .header(HttpHeaders.AUTHORIZATION, bearer("alice")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Rejects a non-numeric establishment header with 400")
    void rejectsMalformedHeader() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .header(HttpHeaders.AUTHORIZATION, bearer("alice"))
                        .header(TenantFilter.ESTABLISHMENT_HEADER, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @DisplayName("Rejects a request without a token with 401, whatever the header")
    void rejectsMissingToken() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .header(TenantFilter.ESTABLISHMENT_HEADER, DemoData.ESTABLISHMENT_A))
                .andExpect(status().isUnauthorized());
    }

    private static String bearer(String username) {
        return "Bearer " + TestJwtFactory.token(username);
    }
}
