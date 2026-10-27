package com.marialuiza.pbl_service_hub_api.repository.v1;

import com.marialuiza.pbl_service_hub_api.model.v1.ServiceRequest;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.Optional;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequest, Long>, JpaSpecificationExecutor<ServiceRequest> {
    Optional<ServiceRequest> findByIdAndClientId(Long id, Long clientId);
    boolean existsByServiceIdAndStatusIn(Long serviceId, Collection<ServiceStatus> statuses);
    boolean existsByClientIdAndStatusIn(Long clientId, Collection<ServiceStatus> statuses);
    boolean existsByServiceProviderIdAndStatusIn(Long providerId, Collection<ServiceStatus> statuses);
}
