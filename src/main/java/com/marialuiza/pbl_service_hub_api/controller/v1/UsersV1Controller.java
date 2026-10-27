package com.marialuiza.pbl_service_hub_api.controller.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.*;
import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.service.v1.AccountService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Usuários")
public class UsersV1Controller {
    private final AccountService accounts;

    public UsersV1Controller(AccountService accounts) { this.accounts = accounts; }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lista usuários (ADMIN)")
    public PageResponse<AccountResponse> list(@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(accounts.list(pageable), AccountResponse::from);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um usuário (o próprio ou ADMIN)")
    public AccountResponse get(@PathVariable Long id) {
        return AccountResponse.from(accounts.getVisible(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza nome, telefone, bio e avatar (o próprio ou ADMIN)")
    public AccountResponse update(@PathVariable Long id, @Valid @RequestBody UpdateAccountRequest input) {
        return AccountResponse.from(accounts.update(id, input));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Exclusão lógica de usuário (ADMIN)")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        accounts.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Altera o papel de um usuário (ADMIN)")
    public AccountResponse changeRole(@PathVariable Long id, @Valid @RequestBody RoleRequest input) {
        return AccountResponse.from(accounts.changeRole(id, Role.valueOf(input.role())));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Ativa ou desativa um usuário (ADMIN)")
    public AccountResponse changeActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest input) {
        return AccountResponse.from(accounts.changeActive(id, input.active()));
    }
}
