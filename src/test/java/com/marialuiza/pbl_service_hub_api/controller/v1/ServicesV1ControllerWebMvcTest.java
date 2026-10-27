package com.marialuiza.pbl_service_hub_api.controller.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ServiceCreateInput;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ServiceResponse;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceCategory;
import com.marialuiza.pbl_service_hub_api.service.v1.ReviewServiceV1;
import com.marialuiza.pbl_service_hub_api.service.v1.ServiceCatalogService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fatia web (@WebMvcTest): só controller, validação e @RestControllerAdvice, com o service mockado.
 * Os filtros de segurança ficam desligados; segurança é coberta pelos testes de integração.
 */
@WebMvcTest(ServicesV1Controller.class)
@AutoConfigureMockMvc(addFilters = false)
class ServicesV1ControllerWebMvcTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ServiceCatalogService services;
    @MockitoBean private ReviewServiceV1 reviews;

    @Test
    @DisplayName("POST /services válido: 201, Location e corpo do serviço")
    void createReturns201WithLocation() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 11, 5, 14, 35);
        when(services.create(any(ServiceCreateInput.class))).thenReturn(new ServiceResponse(12L,
                "Instalação elétrica residencial", "Tomadas, disjuntores e fiação", new BigDecimal("150.00"),
                ServiceCategory.ELETRICA, true, 7L, "Maria Silva", now, now));

        mockMvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Instalação elétrica residencial","description":"Tomadas, disjuntores e fiação",
                                 "price":150.00,"category":"ELETRICA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/services/12"))
                .andExpect(jsonPath("$.providerName").value("Maria Silva"))
                .andExpect(jsonPath("$.createdAt").value("2026-11-05T14:35:00"));
    }

    @Test
    @DisplayName("POST /services inválido: 400 com errors por campo e o service nem é chamado")
    void invalidBodyReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/services").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"ab","price":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.errors[?(@.field == 'title')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'price')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'category')]").exists());
        verify(services, never()).create(any());
    }

    @Test
    @DisplayName("Filtro com enum inválido: 400 listando as categorias aceitas")
    void invalidCategoryFilterReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/services?category=XYZ"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("ELETRICA")));
    }

    @Test
    @DisplayName("ApiException do service vira ProblemDetail com o status certo")
    void apiExceptionBecomesProblemDetail() throws Exception {
        when(services.get(eq(99L))).thenThrow(ApiException.notFound("Serviço não encontrado."));

        mockMvc.perform(get("/api/v1/services/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:not-found"))
                .andExpect(jsonPath("$.detail").value("Serviço não encontrado."))
                .andExpect(jsonPath("$.instance").value("/api/v1/services/99"));
    }
}
