package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ServiceRequestInput;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ServiceRequestResponse;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceCategory;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceEntity;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceRequest;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceStatus;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRequestRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários (Mockito, sem Spring e sem banco) da máquina de estados da seção 4
 * e das regras de abertura de ordem.
 */
@ExtendWith(MockitoExtension.class)
class ServiceRequestServiceV1Test {

    @Mock private ServiceRequestRepository requests;
    @Mock private ServiceRepository services;
    @Mock private CurrentAccountService currentAccount;
    @Spy private MeterRegistry meterRegistry = new SimpleMeterRegistry();
    @InjectMocks private ServiceRequestServiceV1 service;

    private Account provider;
    private Account client;
    private Account outsider;
    private Account admin;
    private ServiceEntity offering;
    private ServiceRequest request;

    @BeforeEach
    void setUp() {
        meterRegistry.clear();
        provider = account(1L, "Prestadora", Role.PROVIDER);
        client = account(2L, "Cliente", Role.CLIENT);
        outsider = account(3L, "Outra pessoa", Role.CLIENT);
        admin = account(4L, "Admin", Role.ADMIN);
        offering = new ServiceEntity("Instalação elétrica", "Tomadas", new BigDecimal("150.00"), ServiceCategory.ELETRICA, provider);
        ReflectionTestUtils.setField(offering, "id", 10L);
        request = new ServiceRequest(offering, client, null, "Apto 302");
        ReflectionTestUtils.setField(request, "id", 20L);
    }

    private static Account account(Long id, String name, Role role) {
        Account account = new Account(name, name.toLowerCase().replace(' ', '.') + "@example.com", "$2a$hash", role);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    // ---------- RN08: transições válidas, por papel ----------

    @ParameterizedTest(name = "RN08 — {0} -> {1} pelo prestador dono")
    @CsvSource({"PENDING, ACCEPTED", "ACCEPTED, IN_PROGRESS", "IN_PROGRESS, COMPLETED", "PENDING, CANCELLED", "ACCEPTED, CANCELLED"})
    void rn08ProviderExecutesValidTransitions(ServiceStatus from, ServiceStatus to) {
        request.setStatus(from);
        when(currentAccount.get()).thenReturn(provider);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        ServiceRequestResponse response = service.changeStatus(20L, to);

        assertThat(response.status()).isEqualTo(to);
        assertThat(meterRegistry.get(ServiceRequestServiceV1.TRANSITIONS_METRIC)
                .tag("to", to.name()).counter().count()).isEqualTo(1.0);
    }

    @ParameterizedTest(name = "RN08 — cliente cancela a partir de {0}")
    @CsvSource({"PENDING", "ACCEPTED"})
    void rn08ClientCancels(ServiceStatus from) {
        request.setStatus(from);
        when(currentAccount.get()).thenReturn(client);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        assertThat(service.changeStatus(20L, ServiceStatus.CANCELLED).status()).isEqualTo(ServiceStatus.CANCELLED);
    }

    @ParameterizedTest(name = "RN08 — {0} -> {1} é proibido (409)")
    @CsvSource({"PENDING, COMPLETED", "PENDING, IN_PROGRESS", "ACCEPTED, COMPLETED", "IN_PROGRESS, CANCELLED",
            "COMPLETED, PENDING", "COMPLETED, CANCELLED", "CANCELLED, PENDING", "PENDING, PENDING"})
    void rn08InvalidTransitionsReturn409(ServiceStatus from, ServiceStatus to) {
        request.setStatus(from);
        when(currentAccount.get()).thenReturn(provider);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.changeStatus(20L, to))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getProblemType()).isEqualTo("invalid-transition");
                    assertThat(e.getMessage()).isEqualTo("Não é possível mudar de " + from + " para " + to + ".");
                });
        assertThat(request.getStatus()).isEqualTo(from);
    }

    @Test
    @DisplayName("RN08 — cliente não pode aceitar a própria ordem (403)")
    void rn08ClientCannotAccept() {
        when(currentAccount.get()).thenReturn(client);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.changeStatus(20L, ServiceStatus.ACCEPTED))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThat(request.getStatus()).isEqualTo(ServiceStatus.PENDING);
    }

    @Test
    @DisplayName("RN08 — ADMIN executa qualquer transição válida")
    void rn08AdminExecutesValidTransition() {
        when(currentAccount.get()).thenReturn(admin);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        assertThat(service.changeStatus(20L, ServiceStatus.ACCEPTED).status()).isEqualTo(ServiceStatus.ACCEPTED);
    }

    @Test
    @DisplayName("RN13 — quem não participa da ordem recebe 403 antes de a transição ser avaliada")
    void rn13OutsiderGets403BeforeTransitionCheck() {
        request.setStatus(ServiceStatus.COMPLETED);
        when(currentAccount.get()).thenReturn(outsider);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.changeStatus(20L, ServiceStatus.PENDING))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    // ---------- RN06 / RN07: abertura de ordem ----------

    @Test
    @DisplayName("RN07 — totalPrice é copiado do preço do serviço na criação e não acompanha reajustes")
    void rn07TotalPriceIsCopied() {
        when(currentAccount.get()).thenReturn(client);
        when(services.findById(10L)).thenReturn(Optional.of(offering));
        when(requests.save(any(ServiceRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ServiceRequestResponse response = service.create(new ServiceRequestInput(10L, null, "<b>oi</b>"));
        offering.setPrice(new BigDecimal("999.00"));

        assertThat(response.totalPrice()).isEqualByComparingTo("150.00");
        assertThat(response.status()).isEqualTo(ServiceStatus.PENDING);
        assertThat(response.notes()).isEqualTo("&lt;b&gt;oi&lt;/b&gt;");
        assertThat(meterRegistry.get(ServiceRequestServiceV1.TRANSITIONS_METRIC)
                .tag("to", "PENDING").counter().count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("RN06 — ninguém contrata o próprio serviço (409)")
    void rn06CannotHireOwnService() {
        when(currentAccount.get()).thenReturn(provider);
        when(services.findById(10L)).thenReturn(Optional.of(offering));

        assertThatThrownBy(() -> service.create(new ServiceRequestInput(10L, null, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(requests, never()).save(any());
    }

    @Test
    @DisplayName("RN06 — serviço inativo não pode ser contratado (409, não 404)")
    void rn06InactiveServiceReturns409() {
        offering.setActive(false);
        when(currentAccount.get()).thenReturn(client);
        when(services.findById(10L)).thenReturn(Optional.of(offering));

        assertThatThrownBy(() -> service.create(new ServiceRequestInput(10L, null, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getProblemType()).isEqualTo("business-rule");
                });
        verify(requests, never()).save(any());
    }

    @Test
    @DisplayName("RN06 — serviço inexistente responde 404")
    void rn06MissingServiceReturns404() {
        when(currentAccount.get()).thenReturn(client);
        when(services.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new ServiceRequestInput(99L, null, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("RN06 — ADMIN não abre ordens (403)")
    void rn06AdminCannotOpenRequests() {
        when(currentAccount.get()).thenReturn(admin);

        assertThatThrownBy(() -> service.create(new ServiceRequestInput(10L, null, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(services, never()).findById(any());
    }
}
