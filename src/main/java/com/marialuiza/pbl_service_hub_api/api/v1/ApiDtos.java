package com.marialuiza.pbl_service_hub_api.api.v1;

import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.*;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {
    }

    /** Cadastro: o e-mail é normalizado (trim + minúsculas) antes da validação, para RN01 valer sempre. */
    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 100) String fullName,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 72)
            @Pattern(regexp = "^(?=.*[A-Z])(?=.*\\d).+$", message = "deve conter ao menos uma letra maiúscula e um número") String password,
            @NotBlank @Pattern(regexp = "CLIENT|PROVIDER", message = "deve ser CLIENT ou PROVIDER") String role) {
        public RegisterRequest {
            fullName = fullName == null ? null : fullName.trim();
            email = email == null ? null : email.trim().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record UpdateAccountRequest(
            @NotBlank @Size(min = 2, max = 100) String fullName,
            @Size(max = 20) String phone,
            @Size(max = 2000) String bio,
            @Size(max = 500) String avatarUrl) {
    }

    public record RoleRequest(@NotBlank @Pattern(regexp = "ADMIN|PROVIDER|CLIENT") String role) {
    }

    public record ActiveRequest(@NotNull Boolean active) {
    }

    public record ServiceRequestInput(
            @NotNull @Positive Long serviceId,
            @Future LocalDateTime scheduledAt,
            @Size(max = 1000) String notes) {
    }

    public record StatusRequest(@NotNull ServiceStatus status) {
    }

    public record ReviewInput(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 1000) String comment) {
    }

    public record ServiceCreateInput(
            @NotBlank @Size(min = 3, max = 150) String title,
            @Size(max = 2000) String description,
            @NotNull @DecimalMin("0.01") @DecimalMax("99999999.99") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @NotNull ServiceCategory category) {
    }

    public record ServiceUpdateInput(
            @NotBlank @Size(min = 3, max = 150) String title,
            @Size(max = 2000) String description,
            @NotNull @DecimalMin("0.01") @DecimalMax("99999999.99") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @NotNull ServiceCategory category,
            Boolean active) {
    }

    public record AccountResponse(Long id, String fullName, String email, Role role, String phone, String bio,
                                  String avatarUrl, boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static AccountResponse from(Account account) {
            return new AccountResponse(account.getId(), account.getFullName(), account.getEmail(), account.getRole(),
                    account.getPhone(), account.getBio(), account.getAvatarUrl(), account.isActive(),
                    account.getCreatedAt(), account.getUpdatedAt());
        }
    }

    public record ServiceResponse(Long id, String title, String description, BigDecimal price, ServiceCategory category,
                                  boolean active, Long providerId, String providerName,
                                  LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static ServiceResponse from(ServiceEntity service) {
            return new ServiceResponse(service.getId(), service.getTitle(), service.getDescription(), service.getPrice(),
                    service.getCategory(), service.isActive(), service.getProvider().getId(),
                    service.getProvider().getFullName(), service.getCreatedAt(), service.getUpdatedAt());
        }
    }

    public record ServiceRequestResponse(Long id, Long serviceId, String serviceTitle, Long clientId, String clientName,
                                         Long providerId, ServiceStatus status, BigDecimal totalPrice,
                                         LocalDateTime scheduledAt, String notes,
                                         LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static ServiceRequestResponse from(ServiceRequest request) {
            return new ServiceRequestResponse(request.getId(), request.getService().getId(), request.getService().getTitle(),
                    request.getClient().getId(), request.getClient().getFullName(),
                    request.getService().getProvider().getId(), request.getStatus(), request.getTotalPrice(),
                    request.getScheduledAt(), request.getNotes(), request.getCreatedAt(), request.getUpdatedAt());
        }
    }

    public record ReviewResponse(Long id, Long requestId, Long serviceId, Long reviewerId, String reviewerName,
                                 short rating, String comment, LocalDateTime createdAt) {
        public static ReviewResponse from(Review review) {
            return new ReviewResponse(review.getId(), review.getRequest().getId(),
                    review.getRequest().getService().getId(), review.getReviewer().getId(),
                    review.getReviewer().getFullName(), review.getRating(), review.getComment(), review.getCreatedAt());
        }
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
    }

    public record PageMetadata(int size, int number, long totalElements, int totalPages) {
    }

    public record PageResponse<T>(List<T> content, PageMetadata page) {
        public static Pageable bounded(Pageable pageable) {
            if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1) {
                throw ApiException.badRequest("page deve ser maior ou igual a 0 e size deve ser maior que 0.");
            }
            return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), pageable.getSort());
        }

        public static <S, T> PageResponse<T> from(Page<S> page, java.util.function.Function<S, T> mapper) {
            return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                    new PageMetadata(page.getSize(), page.getNumber(), page.getTotalElements(), page.getTotalPages()));
        }
    }
}
