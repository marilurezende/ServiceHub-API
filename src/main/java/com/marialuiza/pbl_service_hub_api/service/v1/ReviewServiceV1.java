package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.*;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.v1.*;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceHubReviewRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRequestRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewServiceV1 {
    private final ServiceHubReviewRepository reviews;
    private final ServiceRepository services;
    private final ServiceRequestRepository requests;
    private final CurrentAccountService currentAccount;
    private final ServiceCatalogService catalog;

    public ReviewServiceV1(ServiceHubReviewRepository reviews, ServiceRepository services,
                           ServiceRequestRepository requests, CurrentAccountService currentAccount,
                           ServiceCatalogService catalog) {
        this.catalog = catalog;
        this.reviews = reviews;
        this.services = services;
        this.requests = requests;
        this.currentAccount = currentAccount;
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> forService(Long serviceId, Pageable pageable) {
        ServiceEntity service = services.findById(serviceId)
                .orElseThrow(() -> ApiException.notFound("Serviço não encontrado."));
        if (!service.isActive() && !catalog.canSeeInactive(service)) {
            throw ApiException.notFound("Serviço não encontrado."); // RN12
        }
        return PageResponse.from(reviews.findByRequestServiceId(serviceId, PageResponse.bounded(pageable)), ReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public ReviewResponse get(Long id) {
        return reviews.findById(id).map(ReviewResponse::from)
                .orElseThrow(() -> ApiException.notFound("Avaliação não encontrada."));
    }

    @Transactional
    public ReviewResponse create(Long requestId, ReviewInput input) {
        Account reviewer = currentAccount.get();
        ServiceRequest request = requests.findById(requestId)
                .orElseThrow(() -> ApiException.notFound("Ordem de serviço não encontrada."));
        if (!reviewer.getId().equals(request.getClient().getId())) {
            throw ApiException.forbidden("Somente quem abriu a ordem pode avaliá-la.");
        }
        if (request.getStatus() != ServiceStatus.COMPLETED) {
            throw ApiException.conflict("business-rule", "A ordem precisa estar COMPLETED para receber avaliação.");
        }
        if (reviews.existsByRequestId(requestId)) {
            throw ApiException.conflict("business-rule", "Esta ordem já foi avaliada.");
        }
        Review review = reviews.save(new Review(request, reviewer, input.rating().shortValue(),
                TextSanitizer.escapeHtml(input.comment())));
        return ReviewResponse.from(review);
    }
}
