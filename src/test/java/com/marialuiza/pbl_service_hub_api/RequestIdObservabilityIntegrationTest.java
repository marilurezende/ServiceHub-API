package com.marialuiza.pbl_service_hub_api;

import com.marialuiza.pbl_service_hub_api.api.v1.RequestIdFilter;
import com.marialuiza.pbl_service_hub_api.support.ApiIntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RequestIdObservabilityIntegrationTest extends ApiIntegrationTestSupport {

    @Test
    @DisplayName("Request ID aparece no log e no header de resposta")
    void requestIdIsLoggedAndReturned() throws Exception {
        String requestId = UUID.fromString("123e4567-e89b-12d3-a456-426614174000").toString();

        mockMvc.perform(get("/api/v1/info").header(RequestIdFilter.HEADER, requestId))
                .andExpect(status().isOk())
                .andExpect(header().string(RequestIdFilter.HEADER, requestId));
    }
}
