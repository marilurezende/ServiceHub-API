package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.*;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.*;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRequestRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ServiceCatalogService {
    private static final List<ServiceStatus> ACTIVE_REQUESTS =
            List.of(ServiceStatus.PENDING, ServiceStatus.ACCEPTED, ServiceStatus.IN_PROGRESS);
    private final ServiceRepository services;
    private final ServiceRequestRepository requests;
    private final CurrentAccountService currentAccount;

    public ServiceCatalogService(ServiceRepository services,
                                 ServiceRequestRepository requests, CurrentAccountService currentAccount) {
        this.services = services;
        this.requests = requests;
        this.currentAccount = currentAccount;
    }

    @Transactional(readOnly = true)
    public PageResponse<ServiceResponse> list(ServiceCategory category, Long providerId, BigDecimal minPrice,
                                               BigDecimal maxPrice, String query, Pageable pageable) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw ApiException.badRequest("minPrice não pode ser maior que maxPrice.");
        }
        Specification<ServiceEntity> spec = (root, criteria, cb) -> cb.isTrue(root.get("active"));
        if (category != null) spec = spec.and((root, criteria, cb) -> cb.equal(root.get("category"), category));
        if (providerId != null) spec = spec.and((root, criteria, cb) -> cb.equal(root.get("provider").get("id"), providerId));
        if (minPrice != null) spec = spec.and((root, criteria, cb) -> cb.greaterThanOrEqualTo(root.get("price"), minPrice));
        if (maxPrice != null) spec = spec.and((root, criteria, cb) -> cb.lessThanOrEqualTo(root.get("price"), maxPrice));
        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim().toLowerCase(java.util.Locale.ROOT) + "%";
            spec = spec.and((root, criteria, cb) -> cb.like(cb.lower(root.get("title")), pattern));
        }
        return PageResponse.from(services.findAll(spec, PageResponse.bounded(pageable)), ServiceResponse::from);
    }

    @Transactional(readOnly = true)
    public ServiceResponse get(Long id) {
        ServiceEntity service = services.findById(id).orElseThrow(() -> ApiException.notFound("Serviço não encontrado."));
        if (!service.isActive() && !canSeeInactive(service)) throw ApiException.notFound("Serviço não encontrado.");
        return ServiceResponse.from(service);
    }

    @Transactional
    public ServiceResponse create(ServiceCreateInput input) {
        Account provider = currentAccount.get();
        if (provider.getRole() != Role.PROVIDER) throw ApiException.forbidden("Somente PROVIDER pode publicar serviços.");
        ServiceEntity service = new ServiceEntity(input.title().trim(),
                TextSanitizer.escapeHtml(input.description()), input.price(), input.category(), provider);
        return ServiceResponse.from(services.save(service));
    }

    @Transactional
    public ServiceResponse update(Long id, ServiceUpdateInput input) {
        Account actor = currentAccount.get();
        ServiceEntity service = services.findById(id).orElseThrow(() -> ApiException.notFound("Serviço não encontrado."));
        requireOwnerOrAdmin(actor, service);
        if (Boolean.FALSE.equals(input.active()) && requests.existsByServiceIdAndStatusIn(id, ACTIVE_REQUESTS)) {
            throw ApiException.conflict("business-rule", "Serviço possui ordens de serviço em andamento.");
        }
        service.setTitle(input.title().trim());
        service.setDescription(TextSanitizer.escapeHtml(input.description()));
        service.setPrice(input.price());
        service.setCategory(input.category());
        if (input.active() != null) service.setActive(input.active());
        return ServiceResponse.from(service);
    }

    @Transactional
    public void deactivate(Long id) {
        Account actor = currentAccount.get();
        ServiceEntity service = services.findById(id).orElseThrow(() -> ApiException.notFound("Serviço não encontrado."));
        requireOwnerOrAdmin(actor, service);
        if (requests.existsByServiceIdAndStatusIn(id, ACTIVE_REQUESTS)) {
            throw ApiException.conflict("business-rule", "Serviço possui ordens de serviço em andamento.");
        }
        service.setActive(false);
    }

    /** RN12: serviço inativo continua visível para o dono e para o ADMIN. */
    public boolean canSeeInactive(ServiceEntity service) {
        return currentAccount.find()
                .map(actor -> actor.getRole() == Role.ADMIN || actor.getId().equals(service.getProvider().getId()))
                .orElse(false);
    }

    private void requireOwnerOrAdmin(Account actor, ServiceEntity service) {
        if (actor.getRole() != Role.ADMIN && !actor.getId().equals(service.getProvider().getId())) {
            throw ApiException.forbidden("Somente o dono ou ADMIN pode alterar este serviço.");
        }
    }
}
