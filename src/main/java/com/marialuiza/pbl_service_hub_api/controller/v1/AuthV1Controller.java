package com.marialuiza.pbl_service_hub_api.controller.v1;

import com.marialuiza.pbl_service_hub_api.api.v1.ApiException;
import com.marialuiza.pbl_service_hub_api.api.v1.ApiDtos.*;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import com.marialuiza.pbl_service_hub_api.service.v1.AccountService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticação")
public class AuthV1Controller {
    private final AccountService accounts;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final long tokenLifetimeSeconds;

    public AuthV1Controller(AccountService accounts, AuthenticationManager authenticationManager,
                            JwtEncoder jwtEncoder,
                            @Value("${app.security.jwt-expiration-seconds:86400}") long tokenLifetimeSeconds) {
        this.accounts = accounts;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.tokenLifetimeSeconds = tokenLifetimeSeconds;
    }

    @PostMapping("/register")
    @Operation(summary = "Cadastro público (papel CLIENT ou PROVIDER)")
    public ResponseEntity<AccountResponse> register(@Valid @RequestBody RegisterRequest request) {
        Account account = accounts.register(request);
        return ResponseEntity.created(URI.create("/api/v1/users/" + account.getId()))
                .body(AccountResponse.from(account));
    }

    @PostMapping("/login")
    @Operation(summary = "Login: devolve o JWT (HS256, 24 h)")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        org.springframework.security.core.Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, request.password()));
        } catch (AuthenticationException exception) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "unauthorized",
                    "Credenciais inválidas ou conta inativa.");
        }
        Account account = accounts.getCurrentForEmail(authentication.getName());
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("servicehub-api").issuedAt(now).expiresAt(now.plusSeconds(tokenLifetimeSeconds))
                .subject(account.getEmail()).claim("uid", account.getId())
                .claim("roles", List.of("ROLE_" + account.getRole().name())).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", tokenLifetimeSeconds);
    }

    @GetMapping("/me")
    @Operation(summary = "Perfil do usuário autenticado")
    public AccountResponse me() {
        return AccountResponse.from(accounts.getCurrent());
    }
}
