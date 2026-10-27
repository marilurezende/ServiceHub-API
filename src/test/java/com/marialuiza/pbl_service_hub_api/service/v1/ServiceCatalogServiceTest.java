package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ServiceCreateInput;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ServiceResponse;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ServiceUpdateInput;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceCategory;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceEntity;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Testes unitários das regras de serviço: RN04, RN05, RN10 e RN12. */
@ExtendWith(MockitoExtension.class)
class ServiceCatalogServiceTest {

    @Mock private ServiceRepository services;
    @Mock private ServiceRequestRepository requests;
    @Mock private CurrentAccountService currentAccount;
    @InjectMocks private ServiceCatalogService catalog;

    private Account owner;
    private Account otherProvider;
    private Account admin;
    private ServiceEntity offering;

    @BeforeEach
    void setUp() {
        owner = account(1L, Role.PROVIDER);
        otherProvider = account(2L, Role.PROVIDER);
        admin = account(3L, Role.ADMIN);
        offering = new ServiceEntity("Pintura", null, new BigDecimal("200.00"), ServiceCategory.PINTURA, owner);
        ReflectionTestUtils.setField(offering, "id", 10L);
    }

    private static Account account(Long id, Role role) {
        Account account = new Account("Pessoa " + id, "pessoa" + id + "@example.com", "$2a$hash", role);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private static ServiceUpdateInput update(Boolean active) {
        return new ServiceUpdateInput("Pintura completa", "<b>2 demãos</b>", new BigDecimal("250.00"), ServiceCategory.PINTURA, active);
    }

    @Test
    @DisplayName("RN04 — o prestador do serviço criado é o usuário autenticado")
    void rn04ProviderIsAuthenticatedUser() {
        when(currentAccount.get()).thenReturn(owner);
        when(services.save(any(ServiceEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ServiceResponse response = catalog.create(new ServiceCreateInput("Elétrica", "<script>x</script>",
                new BigDecimal("80.00"), ServiceCategory.ELETRICA));

        assertThat(response.providerId()).isEqualTo(1L);
        assertThat(response.description()).isEqualTo("&lt;script&gt;x&lt;/script&gt;");
    }

    @Test
    @DisplayName("RN04 — CLIENT não publica serviço (403)")
    void rn04ClientCannotPublish() {
        when(currentAccount.get()).thenReturn(account(9L, Role.CLIENT));

        assertThatThrownBy(() -> catalog.create(new ServiceCreateInput("X serviço", null, BigDecimal.TEN, ServiceCategory.OUTROS)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(services, never()).save(any());
    }

    @Test
    @DisplayName("RN05 — outro prestador não altera o serviço (403) e nada muda")
    void rn05OtherProviderCannotUpdate() {
        when(currentAccount.get()).thenReturn(otherProvider);
        when(services.findById(10L)).thenReturn(Optional.of(offering));

        assertThatThrownBy(() -> catalog.update(10L, update(null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThat(offering.getTitle()).isEqualTo("Pintura");
        assertThat(offering.getPrice()).isEqualByComparingTo("200.00");
    }

    @Test
    @DisplayName("RN05 — ADMIN altera qualquer serviço")
    void rn05AdminCanUpdate() {
        when(currentAccount.get()).thenReturn(admin);
        when(services.findById(10L)).thenReturn(Optional.of(offering));

        ServiceResponse response = catalog.update(10L, update(null));

        assertThat(response.title()).isEqualTo("Pintura completa");
        assertThat(response.price()).isEqualByComparingTo("250.00");
    }

    @Test
    @DisplayName("RN10 — serviço com ordens ativas não pode ser desativado (409)")
    void rn10CannotDeactivateWithActiveRequests() {
        when(currentAccount.get()).thenReturn(owner);
        when(services.findById(10L)).thenReturn(Optional.of(offering));
        when(requests.existsByServiceIdAndStatusIn(eq(10L), anyCollection())).thenReturn(true);

        assertThatThrownBy(() -> catalog.deactivate(10L))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(offering.isActive()).isTrue();
    }

    @Test
    @DisplayName("RN10 — PUT com active=false também respeita as ordens ativas (409)")
    void rn10PutInactiveWithActiveRequests() {
        when(currentAccount.get()).thenReturn(owner);
        when(services.findById(10L)).thenReturn(Optional.of(offering));
        when(requests.existsByServiceIdAndStatusIn(eq(10L), anyCollection())).thenReturn(true);

        assertThatThrownBy(() -> catalog.update(10L, update(false)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("RN12 — serviço inativo responde 404 para o público")
    void rn12InactiveServiceIsHiddenFromPublic() {
        offering.setActive(false);
        when(services.findById(10L)).thenReturn(Optional.of(offering));
        when(currentAccount.find()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalog.get(10L))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("RN12 — dono continua vendo o serviço inativo")
    void rn12OwnerStillSeesInactiveService() {
        offering.setActive(false);
        when(services.findById(10L)).thenReturn(Optional.of(offering));
        when(currentAccount.find()).thenReturn(Optional.of(owner));

        assertThat(catalog.get(10L).active()).isFalse();
    }
}
