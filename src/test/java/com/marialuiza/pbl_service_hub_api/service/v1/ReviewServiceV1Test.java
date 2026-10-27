package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ReviewInput;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ReviewResponse;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import com.marialuiza.pbl_service_hub_api.model.v1.Review;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceCategory;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceEntity;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceRequest;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceStatus;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceHubReviewRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Testes unitários da RN09 (avaliações). */
@ExtendWith(MockitoExtension.class)
class ReviewServiceV1Test {

    @Mock private ServiceHubReviewRepository reviews;
    @Mock private ServiceRepository services;
    @Mock private ServiceRequestRepository requests;
    @Mock private CurrentAccountService currentAccount;
    @Mock private ServiceCatalogService catalog;
    @InjectMocks private ReviewServiceV1 service;

    private Account provider;
    private Account client;
    private ServiceRequest request;

    @BeforeEach
    void setUp() {
        provider = new Account("Prestadora", "prestadora@example.com", "$2a$hash", Role.PROVIDER);
        ReflectionTestUtils.setField(provider, "id", 1L);
        client = new Account("Cliente", "cliente@example.com", "$2a$hash", Role.CLIENT);
        ReflectionTestUtils.setField(client, "id", 2L);
        ServiceEntity offering = new ServiceEntity("Faxina", null, new BigDecimal("120.00"), ServiceCategory.LIMPEZA, provider);
        ReflectionTestUtils.setField(offering, "id", 10L);
        request = new ServiceRequest(offering, client, null, null);
        ReflectionTestUtils.setField(request, "id", 20L);
    }

    @Test
    @DisplayName("RN09 — cliente avalia ordem COMPLETED; comentário é sanitizado")
    void rn09ClientReviewsCompletedRequest() {
        request.setStatus(ServiceStatus.COMPLETED);
        when(currentAccount.get()).thenReturn(client);
        when(requests.findById(20L)).thenReturn(Optional.of(request));
        when(reviews.existsByRequestId(20L)).thenReturn(false);
        when(reviews.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response = service.create(20L, new ReviewInput(5, "<i>Ótimo</i>"));

        assertThat(response.rating()).isEqualTo((short) 5);
        assertThat(response.reviewerId()).isEqualTo(2L);
        assertThat(response.comment()).isEqualTo("&lt;i&gt;Ótimo&lt;/i&gt;");
    }

    @Test
    @DisplayName("RN09 — só quem abriu a ordem avalia (403)")
    void rn09OnlyClientReviews() {
        request.setStatus(ServiceStatus.COMPLETED);
        when(currentAccount.get()).thenReturn(provider);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.create(20L, new ReviewInput(5, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(reviews, never()).save(any());
    }

    @Test
    @DisplayName("RN09 — ordem ainda não concluída não pode ser avaliada (409)")
    void rn09OnlyAfterCompleted() {
        request.setStatus(ServiceStatus.IN_PROGRESS);
        when(currentAccount.get()).thenReturn(client);
        when(requests.findById(20L)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.create(20L, new ReviewInput(5, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(reviews, never()).save(any());
    }

    @Test
    @DisplayName("RN09 — uma única avaliação por ordem (409)")
    void rn09OnlyOnce() {
        request.setStatus(ServiceStatus.COMPLETED);
        when(currentAccount.get()).thenReturn(client);
        when(requests.findById(20L)).thenReturn(Optional.of(request));
        when(reviews.existsByRequestId(20L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(20L, new ReviewInput(4, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(reviews, never()).save(any());
    }
}
