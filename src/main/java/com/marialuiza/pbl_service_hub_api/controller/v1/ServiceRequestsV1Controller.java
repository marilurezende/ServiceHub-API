package com.marialuiza.pbl_service_hub_api.controller.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.*;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceStatus;
import com.marialuiza.pbl_service_hub_api.service.v1.ReviewServiceV1;
import com.marialuiza.pbl_service_hub_api.service.v1.ServiceRequestServiceV1;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/service-requests")
@Tag(name = "Ordens de serviço")
public class ServiceRequestsV1Controller {
    private final ServiceRequestServiceV1 requests;
    private final ReviewServiceV1 reviews;

    public ServiceRequestsV1Controller(ServiceRequestServiceV1 requests, ReviewServiceV1 reviews) {
        this.requests = requests;
        this.reviews = reviews;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CLIENT', 'PROVIDER')")
    @Operation(summary = "Abre uma ordem de serviço (CLIENT ou PROVIDER; ADMIN não abre ordens)")
    public ResponseEntity<ServiceRequestResponse> create(@Valid @RequestBody ServiceRequestInput input) {
        ServiceRequestResponse created = requests.create(input);
        return ResponseEntity.created(URI.create("/api/v1/service-requests/" + created.id())).body(created);
    }

    @GetMapping
    @Operation(summary = "Lista as ordens em que o usuário participa (ADMIN vê todas)")
    public PageResponse<ServiceRequestResponse> list(@RequestParam(required = false) ServiceStatus status,
                                                      @RequestParam(required = false) String role,
                                                      @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return requests.list(status, role, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe de uma ordem (cliente, prestador do serviço ou ADMIN)")
    public ServiceRequestResponse get(@PathVariable Long id) { return requests.get(id); }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Muda o status conforme a máquina de estados (seção 4)")
    public ServiceRequestResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest input) {
        return requests.changeStatus(id, input.status());
    }

    @PostMapping("/{id}/reviews")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Avalia uma ordem concluída (somente o cliente da ordem, uma vez)")
    public ResponseEntity<ReviewResponse> review(@PathVariable Long id, @Valid @RequestBody ReviewInput input) {
        ReviewResponse created = reviews.create(id, input);
        return ResponseEntity.created(URI.create("/api/v1/reviews/" + created.id())).body(created);
    }
}
