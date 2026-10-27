package com.marialuiza.pbl_service_hub_api;

import com.marialuiza.pbl_service_hub_api.repository.v1.AccountRepository;
import com.marialuiza.pbl_service_hub_api.support.ApiIntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Um teste por regra de negócio da seção 9 do Mapa (RN01–RN13), percorrendo a API de ponta a ponta.
 * Para demonstrar na banca: quebre a regra no service e rode só o teste daquela RN.
 */
class BusinessRulesIntegrationTest extends ApiIntegrationTestSupport {

    @Autowired
    private AccountRepository accountRepository;

    @Test
    @DisplayName("RN01 — e-mail é único sem diferenciar maiúsculas (409) e é salvo normalizado")
    void rn01EmailUniqueCaseInsensitive() throws Exception {
        String email = uniqueEmail("rn01");
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Maria Silva","email":"  %s  ","password":"Senha1234","role":"CLIENT"}
                                """.formatted(email.toUpperCase(Locale.ROOT))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/users/")))
                .andExpect(jsonPath("$.email").value(email));

        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Duplicada","email":"%s","password":"Senha1234","role":"CLIENT"}
                                """.formatted(email)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:email-already-exists"));
    }

    @Test
    @DisplayName("RN02 — senha gravada só como hash BCrypt e nunca devolvida")
    void rn02PasswordOnlyAsBcryptHash() throws Exception {
        TestUser user = newUser("CLIENT");
        String hash = accountRepository.findById(user.id()).orElseThrow().getPasswordHash();
        assertThat(hash).startsWith("$2").isNotEqualTo(PASSWORD);

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", user.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("RN03 — cadastro aceita só CLIENT/PROVIDER (400) e só ADMIN altera papéis (403)")
    void rn03RoleRules() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Tentativa","email":"%s","password":"Senha1234","role":"ADMIN"}
                                """.formatted(uniqueEmail("rn03"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("role"));

        TestUser client = newUser("CLIENT");
        mockMvc.perform(patch("/api/v1/users/" + client.id() + "/role").header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"PROVIDER\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/users/" + client.id() + "/role").header("Authorization", admin().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"PROVIDER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PROVIDER"));
    }

    @Test
    @DisplayName("RN04 — o prestador do serviço é sempre o usuário do token (providerId do corpo é ignorado)")
    void rn04ProviderComesFromToken() throws Exception {
        TestUser provider = newUser("PROVIDER");
        mockMvc.perform(post("/api/v1/services").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":999,"providerId":1,"title":"Pintura de parede","price":90.00,"category":"PINTURA"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.providerId").value(provider.id()));
    }

    @Test
    @DisplayName("RN05 — só o dono ou um ADMIN altera ou desativa um serviço (403)")
    void rn05OnlyOwnerOrAdminChangesService() throws Exception {
        TestUser owner = newUser("PROVIDER");
        TestUser other = newUser("PROVIDER");
        long serviceId = createService(owner, "100.00");
        String body = """
                {"title":"Alteração","price":120.00,"category":"ELETRICA"}
                """;

        mockMvc.perform(put("/api/v1/services/" + serviceId).header("Authorization", other.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/services/" + serviceId).header("Authorization", other.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/services/" + serviceId).header("Authorization", admin().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("RN06 — ADMIN não abre ordens (403); ninguém contrata o próprio serviço nem serviço inativo (409)")
    void rn06RequestCreationRules() throws Exception {
        TestUser provider = newUser("PROVIDER");
        TestUser client = newUser("CLIENT");
        long serviceId = createService(provider, "80.00");
        String body = "{\"serviceId\":" + serviceId + "}";

        mockMvc.perform(post("/api/v1/service-requests").header("Authorization", admin().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/service-requests").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/v1/services/" + serviceId).header("Authorization", provider.bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/service-requests").header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:business-rule"));
    }

    @Test
    @DisplayName("RN07 — totalPrice é o preço no momento da criação e não muda quando o serviço é reajustado")
    void rn07PriceIsFrozen() throws Exception {
        TestUser provider = newUser("PROVIDER");
        TestUser client = newUser("CLIENT");
        long serviceId = createService(provider, "150.00");
        long requestId = openRequest(client, serviceId);

        mockMvc.perform(put("/api/v1/services/" + serviceId).header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Instalação elétrica","price":300.00,"category":"ELETRICA"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/service-requests/" + requestId).header("Authorization", client.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPrice").value(150.00));
    }

    @Test
    @DisplayName("RN08 — mudanças de status seguem a seção 4: transição proibida 409, papel errado 403")
    void rn08StatusTransitions() throws Exception {
        TestUser provider = newUser("PROVIDER");
        TestUser client = newUser("CLIENT");
        long requestId = openRequest(client, createService(provider, "60.00"));

        mockMvc.perform(patch("/api/v1/service-requests/" + requestId + "/status").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:invalid-transition"))
                .andExpect(jsonPath("$.detail").value("Não é possível mudar de PENDING para COMPLETED."));
        mockMvc.perform(patch("/api/v1/service-requests/" + requestId + "/status").header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isForbidden());

        complete(provider, requestId);
        mockMvc.perform(patch("/api/v1/service-requests/" + requestId + "/status").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PENDING\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Não é possível mudar de COMPLETED para PENDING."));
    }

    @Test
    @DisplayName("RN09 — só quem abriu a ordem avalia (403), só depois de COMPLETED e uma única vez (409)")
    void rn09ReviewRules() throws Exception {
        TestUser provider = newUser("PROVIDER");
        TestUser client = newUser("CLIENT");
        long requestId = openRequest(client, createService(provider, "70.00"));
        String review = "{\"rating\":5,\"comment\":\"Pontual e caprichosa.\"}";

        mockMvc.perform(post("/api/v1/service-requests/" + requestId + "/reviews").header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(review))
                .andExpect(status().isConflict());

        complete(provider, requestId);
        mockMvc.perform(post("/api/v1/service-requests/" + requestId + "/reviews").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(review))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/service-requests/" + requestId + "/reviews").header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(review))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/v1/reviews/")))
                .andExpect(jsonPath("$.rating").value(5));
        mockMvc.perform(post("/api/v1/service-requests/" + requestId + "/reviews").header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("RN10 — usuário ou serviço com ordens PENDING/ACCEPTED/IN_PROGRESS não pode ser excluído (409)")
    void rn10CannotDeleteWithActiveRequests() throws Exception {
        TestUser provider = newUser("PROVIDER");
        TestUser client = newUser("CLIENT");
        long serviceId = createService(provider, "55.00");
        long requestId = openRequest(client, serviceId);
        TestUser admin = admin();

        mockMvc.perform(delete("/api/v1/services/" + serviceId).header("Authorization", provider.bearer()))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/v1/users/" + provider.id()).header("Authorization", admin.bearer()))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/v1/users/" + client.id()).header("Authorization", admin.bearer()))
                .andExpect(status().isConflict());

        complete(provider, requestId);
        mockMvc.perform(delete("/api/v1/services/" + serviceId).header("Authorization", provider.bearer()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("RN11 — desativar usuário desativa os serviços dele; ele não faz login e o token antigo deixa de valer (401)")
    void rn11DeactivatedUserLosesAccess() throws Exception {
        TestUser provider = newUser("PROVIDER");
        long serviceId = createService(provider, "45.00");

        mockMvc.perform(patch("/api/v1/users/" + provider.id() + "/active").header("Authorization", admin().bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", provider.bearer()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + provider.email() + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/services/" + serviceId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("RN12 — serviço inativo some das listagens e dá 404 ao público; dono e ADMIN continuam vendo")
    void rn12InactiveServiceVisibility() throws Exception {
        TestUser provider = newUser("PROVIDER");
        long serviceId = createService(provider, "35.00");
        mockMvc.perform(delete("/api/v1/services/" + serviceId).header("Authorization", provider.bearer()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/services/" + serviceId)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/services/" + serviceId + "/reviews")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/services?providerId=" + provider.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
        mockMvc.perform(get("/api/v1/services/" + serviceId).header("Authorization", provider.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/v1/services/" + serviceId).header("Authorization", admin().bearer()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("RN13 — cada pessoa só vê o próprio perfil e as ordens em que participa (403); ADMIN vê tudo")
    void rn13OnlyOwnProfileAndRequests() throws Exception {
        TestUser provider = newUser("PROVIDER");
        TestUser client = newUser("CLIENT");
        TestUser outsider = newUser("CLIENT");
        long requestId = openRequest(client, createService(provider, "25.00"));

        mockMvc.perform(get("/api/v1/service-requests/" + requestId).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/users/" + client.id()).header("Authorization", outsider.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/service-requests/" + requestId).header("Authorization", provider.bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/service-requests/" + requestId).header("Authorization", admin().bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/service-requests").header("Authorization", outsider.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }
}
