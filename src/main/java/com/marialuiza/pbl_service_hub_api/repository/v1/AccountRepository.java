package com.marialuiza.pbl_service_hub_api.repository.v1;

import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    long countByRoleAndActiveTrue(Role role);
}
