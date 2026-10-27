package com.marialuiza.pbl_service_hub_api.controller.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.ReviewResponse;
import com.marialuiza.pbl_service_hub_api.service.v1.ReviewServiceV1;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reviews")
@Tag(name = "Avaliações")
public class ReviewsV1Controller {
    private final ReviewServiceV1 reviews;

    public ReviewsV1Controller(ReviewServiceV1 reviews) { this.reviews = reviews; }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta uma avaliação")
    public ReviewResponse get(@PathVariable Long id) { return reviews.get(id); }
}
