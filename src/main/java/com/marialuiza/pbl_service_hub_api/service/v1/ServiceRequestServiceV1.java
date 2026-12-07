package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.*;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.*;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRequestRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceRequestServiceV1 {
    public static final String TRANSITIONS_METRIC = "servicehub.service_requests.transitions";

    private final ServiceRequestRepository requests;
    private final ServiceRepository services;
    private final CurrentAccountService currentAccount;
    private final MeterRegistry meterRegistry;

    public ServiceRequestServiceV1(ServiceRequestRepository requests, ServiceRepository services,
                                   CurrentAccountService currentAccount, MeterRegistry meterRegistry) {
        this.requests = requests;
        this.services = services;
        this.currentAccount = currentAccount;
        this.meterRegistry = meterRegistry;
    }

    @Transactional
    public ServiceRequestResponse create(ServiceRequestInput input) {
        Account client = currentAccount.get();
        if (client.getRole() == Role.ADMIN) {
            throw ApiException.forbidden("ADMIN não pode abrir ordens de serviço.");
        }
        ServiceEntity service = services.findById(input.serviceId())
                .orElseThrow(() -> ApiException.notFound("Serviço não encontrado."));
        if (!service.isActive()) {
            // RN06: serviço existe, mas está inativo -> regra violada (409), não recurso inexistente (404)
            throw ApiException.conflict("business-rule", "O serviço está inativo e não pode ser contratado.");
        }
        if (service.getProvider().getId().equals(client.getId())) {
            throw ApiException.conflict("business-rule", "Não é permitido contratar o próprio serviço.");
        }
        ServiceRequest request = requests.save(new ServiceRequest(service, client, input.scheduledAt(),
                TextSanitizer.escapeHtml(input.notes())));
        countTransition(ServiceStatus.PENDING);
        return ServiceRequestResponse.from(request);
    }

    @Transactional(readOnly = true)
    public PageResponse<ServiceRequestResponse> list(ServiceStatus status, String role, Pageable pageable) {
        Account actor = currentAccount.get();
        Specification<ServiceRequest> spec = (root, query, cb) -> cb.conjunction();
        if (actor.getRole() != Role.ADMIN) {
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.equal(root.get("client").get("id"), actor.getId()),
                    cb.equal(root.get("service").get("provider").get("id"), actor.getId())));
        }
        if (status != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        if (role != null) {
            if (!role.equals("client") && !role.equals("provider")) {
                throw ApiException.badRequest("O filtro role deve ser client ou provider.");
            }
            String participant = role.equals("client") ? "client" : "service";
            if (participant.equals("client")) {
                spec = spec.and((root, query, cb) -> cb.equal(root.get("client").get("id"), actor.getId()));
            } else {
                spec = spec.and((root, query, cb) -> cb.equal(root.get("service").get("provider").get("id"), actor.getId()));
            }
        }
        Page<ServiceRequest> page = requests.findAll(spec, PageResponse.bounded(pageable));
        return PageResponse.from(page, ServiceRequestResponse::from);
    }

    @Transactional(readOnly = true)
    public ServiceRequestResponse get(Long id) {
        Account actor = currentAccount.get();
        ServiceRequest request = requests.findById(id)
                .orElseThrow(() -> ApiException.notFound("Ordem de serviço não encontrada."));
        ensureParticipant(actor, request);
        return ServiceRequestResponse.from(request);
    }

    @Transactional
    public ServiceRequestResponse changeStatus(Long id, ServiceStatus target) {
        Account actor = currentAccount.get();
        ServiceRequest request = requests.findById(id)
                .orElseThrow(() -> ApiException.notFound("Ordem de serviço não encontrada."));
        ensureParticipant(actor, request);
        ServiceStatus current = request.getStatus();
        boolean provider = request.getService().getProvider().getId().equals(actor.getId());
        boolean client = request.getClient().getId().equals(actor.getId());
        boolean admin = actor.getRole() == Role.ADMIN;
        boolean transitionExists = switch (current) {
            case PENDING -> target == ServiceStatus.ACCEPTED || target == ServiceStatus.CANCELLED;
            case ACCEPTED -> target == ServiceStatus.IN_PROGRESS || target == ServiceStatus.CANCELLED;
            case IN_PROGRESS -> target == ServiceStatus.COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
        if (!transitionExists) {
            throw ApiException.conflict("invalid-transition",
                    "Não é possível mudar de " + current + " para " + target + ".");
        }
        boolean allowed = switch (target) {
            case ACCEPTED, IN_PROGRESS, COMPLETED -> provider || admin;
            case CANCELLED -> client || provider || admin;
            case PENDING -> false;
        };
        if (!allowed) throw ApiException.forbidden("Seu papel não pode executar esta transição.");
        request.setStatus(target);
        countTransition(target);
        return ServiceRequestResponse.from(request);
    }

    private void countTransition(ServiceStatus to) {
        meterRegistry.counter(TRANSITIONS_METRIC, "to", to.name()).increment();
    }

    private void ensureParticipant(Account actor, ServiceRequest request) {
        boolean participant = actor.getRole() == Role.ADMIN
                || actor.getId().equals(request.getClient().getId())
                || actor.getId().equals(request.getService().getProvider().getId());
        if (!participant) throw ApiException.forbidden("Você não participa desta ordem de serviço.");
    }
}
