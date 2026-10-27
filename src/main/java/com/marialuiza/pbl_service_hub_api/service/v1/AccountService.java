package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.RegisterRequest;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.UpdateAccountRequest;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.PageResponse;
import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import com.marialuiza.pbl_service_hub_api.model.v1.ServiceStatus;
import com.marialuiza.pbl_service_hub_api.repository.v1.AccountRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRepository;
import com.marialuiza.pbl_service_hub_api.repository.v1.ServiceRequestRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AccountService {
    private static final List<ServiceStatus> ACTIVE_REQUESTS =
            List.of(ServiceStatus.PENDING, ServiceStatus.ACCEPTED, ServiceStatus.IN_PROGRESS);
    private final AccountRepository accounts;
    private final ServiceRepository services;
    private final ServiceRequestRepository requests;
    private final PasswordEncoder passwordEncoder;
    private final CurrentAccountService currentAccount;

    public AccountService(AccountRepository accounts, ServiceRepository services, ServiceRequestRepository requests,
                          PasswordEncoder passwordEncoder, CurrentAccountService currentAccount) {
        this.accounts = accounts;
        this.services = services;
        this.requests = requests;
        this.passwordEncoder = passwordEncoder;
        this.currentAccount = currentAccount;
    }

    @Transactional
    public Account register(RegisterRequest input) {
        String email = normalizeEmail(input.email());
        if (accounts.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("email-already-exists", "Já existe uma conta com este e-mail.");
        }
        return accounts.save(new Account(input.fullName().trim(), email, passwordEncoder.encode(input.password()),
                Role.valueOf(input.role())));
    }

    public Account getCurrent() {
        return currentAccount.get();
    }

    public Account getCurrentForEmail(String email) {
        return accounts.findByEmailIgnoreCase(email)
                .filter(Account::isActive)
                .orElseThrow(() -> ApiException.notFound("Usuário autenticado não encontrado."));
    }

    public Page<Account> list(Pageable pageable) {
        requireAdmin();
        return accounts.findAll(PageResponse.bounded(pageable));
    }

    public Account getVisible(Long id) {
        Account actor = currentAccount.get();
        if (!actor.getId().equals(id) && actor.getRole() != Role.ADMIN) {
            throw ApiException.forbidden("Você só pode consultar o próprio perfil.");
        }
        return accounts.findById(id).orElseThrow(() -> ApiException.notFound("Usuário não encontrado."));
    }

    @Transactional
    public Account update(Long id, UpdateAccountRequest input) {
        Account actor = currentAccount.get();
        Account target = accounts.findById(id).orElseThrow(() -> ApiException.notFound("Usuário não encontrado."));
        if (!actor.getId().equals(id) && actor.getRole() != Role.ADMIN) {
            throw ApiException.forbidden("Você só pode editar o próprio perfil.");
        }
        target.setFullName(input.fullName().trim());
        target.setPhone(input.phone());
        target.setBio(TextSanitizer.escapeHtml(input.bio()));
        target.setAvatarUrl(input.avatarUrl());
        return target;
    }

    @Transactional
    public Account changeRole(Long id, Role role) {
        Account actor = requireAdmin();
        Account target = accounts.findById(id).orElseThrow(() -> ApiException.notFound("Usuário não encontrado."));
        if (actor.getId().equals(id) || (target.getRole() == Role.ADMIN && role != Role.ADMIN && adminCount() <= 1)) {
            throw ApiException.conflict("business-rule", "Não é permitido alterar o próprio papel ou remover o último ADMIN.");
        }
        target.setRole(role);
        return target;
    }

    @Transactional
    public Account changeActive(Long id, boolean active) {
        Account actor = requireAdmin();
        Account target = accounts.findById(id).orElseThrow(() -> ApiException.notFound("Usuário não encontrado."));
        if (active) {
            target.setActive(true);
            return target;
        }
        ensureCanDeactivate(actor, target);
        target.setActive(false);
        services.findByProviderId(id).forEach(service -> service.setActive(false));
        return target;
    }

    @Transactional
    public void deactivate(Long id) {
        Account actor = requireAdmin();
        Account target = accounts.findById(id).orElseThrow(() -> ApiException.notFound("Usuário não encontrado."));
        ensureCanDeactivate(actor, target);
        target.setActive(false);
        services.findByProviderId(id).forEach(service -> service.setActive(false));
    }

    private void ensureCanDeactivate(Account actor, Account target) {
        if (actor.getId().equals(target.getId())) {
            throw ApiException.conflict("business-rule", "Não é permitido desativar a própria conta.");
        }
        if (target.getRole() == Role.ADMIN && adminCount() <= 1) {
            throw ApiException.conflict("business-rule", "Não é permitido desativar o último ADMIN.");
        }
        if (requests.existsByClientIdAndStatusIn(target.getId(), ACTIVE_REQUESTS)) {
            throw ApiException.conflict("business-rule", "Usuário possui ordens de serviço em andamento.");
        }
        if (requests.existsByServiceProviderIdAndStatusIn(target.getId(), ACTIVE_REQUESTS)) {
            throw ApiException.conflict("business-rule", "Prestador possui ordens de serviço em andamento.");
        }
    }

    private long adminCount() {
        return accounts.countByRoleAndActiveTrue(Role.ADMIN);
    }

    private Account requireAdmin() {
        Account actor = currentAccount.get();
        if (actor.getRole() != Role.ADMIN) throw ApiException.forbidden("A operação exige papel ADMIN.");
        return actor;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
