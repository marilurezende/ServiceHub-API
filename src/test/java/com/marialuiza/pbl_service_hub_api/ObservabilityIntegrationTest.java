package com.marialuiza.pbl_service_hub_api;

import com.marialuiza.pbl_service_hub_api.service.v1.ServiceRequestServiceV1;
import com.marialuiza.pbl_service_hub_api.support.ApiIntegrationTestSupport;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ObservabilityIntegrationTest extends ApiIntegrationTestSupport {

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    @DisplayName("Métrica de transições conta a ordem concluída")
    void transitionMetricCountsCompleted() throws Exception {
        double before = count("COMPLETED");
        TestUser provider = newUser("PROVIDER");
        TestUser client = newUser("CLIENT");
        long requestId = openRequest(client, createService(provider, "100.00"));

        complete(provider, requestId);

        assertThat(count("COMPLETED")).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("/actuator/prometheus: ADMIN vê a métrica, CLIENT recebe 403")
    void prometheusOnlyForAdmin() throws Exception {
        TestUser client = newUser("CLIENT");
        openRequest(client, createService(newUser("PROVIDER"), "50.00"));

        mockMvc.perform(get("/actuator/prometheus")
                        .header("Authorization", admin().bearer()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("servicehub_service_requests_transitions_total")));

        mockMvc.perform(get("/actuator/prometheus")
                        .header("Authorization", client.bearer()))
                .andExpect(status().isForbidden());
    }

    private double count(String to) {
        var counter = meterRegistry.find(ServiceRequestServiceV1.TRANSITIONS_METRIC)
                .tag("to", to)
                .counter();
        return counter == null ? 0 : counter.count();
    }
}
