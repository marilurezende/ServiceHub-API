package com.marialuiza.pbl_service_hub_api;

import com.marialuiza.pbl_service_hub_api.support.ApiIntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Seção 10 do Mapa: percorre todas as rotas protegidas e confirma 401 (ProblemDetail) sem token
 * e com token inválido.
 */
class ProtectedRoutesTest extends ApiIntegrationTestSupport {

    @Test
    @DisplayName("Métricas do Actuator ficam restritas a ADMIN")
    void actuatorMetricsAreAdminOnly() throws Exception {
        TestUser client = newUser("CLIENT");
        mockMvc.perform(request(HttpMethod.GET, "/actuator/metrics")
                        .header("Authorization", client.bearer()))
                .andExpect(status().isForbidden());

        mockMvc.perform(request(HttpMethod.GET, "/actuator/metrics")
                        .header("Authorization", admin().bearer()))
                .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{0} {1} sem token -> 401")
    @DisplayName("Rotas protegidas exigem token")
    @CsvSource({
            "GET, /api/v1/auth/me",
            "GET, /api/v1/users",
            "GET, /api/v1/users/1",
            "PUT, /api/v1/users/1",
            "DELETE, /api/v1/users/1",
            "PATCH, /api/v1/users/1/role",
            "PATCH, /api/v1/users/1/active",
            "POST, /api/v1/services",
            "PUT, /api/v1/services/1",
            "DELETE, /api/v1/services/1",
            "POST, /api/v1/service-requests",
            "GET, /api/v1/service-requests",
            "GET, /api/v1/service-requests/1",
            "PATCH, /api/v1/service-requests/1/status",
            "POST, /api/v1/service-requests/1/reviews",
            "GET, /actuator/metrics",
            "GET, /actuator/prometheus"
    })
    void protectedRouteWithoutTokenReturns401(String method, String path) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:unauthorized"))
                .andExpect(header().exists("X-Request-Id"));
    }

    @ParameterizedTest(name = "{0} {1} com token inválido -> 401")
    @DisplayName("Token inválido é recusado")
    @CsvSource({
            "GET, /api/v1/auth/me",
            "GET, /api/v1/service-requests"
    })
    void invalidTokenReturns401(String method, String path) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path)
                        .header("Authorization", "Bearer token.invalido.123"))
                .andExpect(status().isUnauthorized());
    }
}
