package com.marialuiza.pbl_service_hub_api.controller.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.*;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceCategory;
import com.marialuiza.pbl_service_hub_api.service.v1.ServiceCatalogService;
import com.marialuiza.pbl_service_hub_api.service.v1.ReviewServiceV1;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/services")
@Tag(name = "Serviços")
public class ServicesV1Controller {
    private final ServiceCatalogService services;
    private final ReviewServiceV1 reviews;

    public ServicesV1Controller(ServiceCatalogService services, ReviewServiceV1 reviews) {
        this.services = services;
        this.reviews = reviews;
    }

    @GetMapping
    @Operation(summary = "Catálogo público de serviços ativos, com filtros")
    public PageResponse<ServiceResponse> list(@RequestParam(required = false) ServiceCategory category,
                                               @RequestParam(required = false) Long providerId,
                                               @RequestParam(required = false) BigDecimal minPrice,
                                               @RequestParam(required = false) BigDecimal maxPrice,
                                               @RequestParam(required = false) String q,
                                               @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return services.list(category, providerId, minPrice, maxPrice, q, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe de um serviço (inativo: só dono e ADMIN)")
    public ServiceResponse get(@PathVariable Long id) { return services.get(id); }

    @PostMapping
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Publica um serviço (PROVIDER; o prestador é o usuário do token)")
    public ResponseEntity<ServiceResponse> create(@Valid @RequestBody ServiceCreateInput input) {
        ServiceResponse created = services.create(input);
        return ResponseEntity.created(URI.create("/api/v1/services/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza um serviço (dono ou ADMIN)")
    public ServiceResponse update(@PathVariable Long id, @Valid @RequestBody ServiceUpdateInput input) {
        return services.update(id, input);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Exclusão lógica de um serviço (dono ou ADMIN)")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        services.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/reviews")
    @Operation(summary = "Avaliações de um serviço")
    public PageResponse<ReviewResponse> reviews(@PathVariable Long id,
                                                @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return reviews.forService(id, pageable);
    }
}
