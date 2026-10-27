package com.marialuiza.pbl_service_hub_api.service.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import com.marialuiza.pbl_service_hub_api.repository.v1.AccountRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Resolve o usuário autenticado a partir do claim {@code uid} do JWT.
 * O dono de um recurso é sempre conferido com este usuário, nunca com um id vindo do corpo (OWASP API1).
 */
@Service
public class CurrentAccountService {
    private final AccountRepository accounts;

    public CurrentAccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Usuário autenticado e ativo; lança 403 se não houver um. */
    public Account get() {
        return find().orElseThrow(() -> ApiException.forbidden("Conta inativa, inexistente ou não autenticada."));
    }

    /** Usuário autenticado e ativo, se houver (usado em rotas públicas que mudam o resultado para dono/ADMIN). */
    public Optional<Account> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwt)) {
            return Optional.empty();
        }
        Object uid = jwt.getToken().getClaim("uid");
        if (!(uid instanceof Number number)) {
            return Optional.empty();
        }
        return accounts.findById(number.longValue()).filter(Account::isActive);
    }
}
