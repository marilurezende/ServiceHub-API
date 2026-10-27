package com.marialuiza.pbl_service_hub_api.repository.v1;

import com.marialuiza.pbl_service_hub_api.model.v1.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceHubReviewRepository extends JpaRepository<Review, Long> {
    boolean existsByRequestId(Long requestId);
    Page<Review> findByRequestServiceId(Long serviceId, Pageable pageable);
}
