package com.marialuiza.pbl_service_hub_api.repository.v1;

import com.marialuiza.pbl_service_hub_api.model.v1.ServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface ServiceRepository extends JpaRepository<ServiceEntity, Long>, JpaSpecificationExecutor<ServiceEntity> {
    List<ServiceEntity> findByProviderId(Long providerId);
}
