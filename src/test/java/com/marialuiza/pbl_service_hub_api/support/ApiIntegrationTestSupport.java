package com.marialuiza.pbl_service_hub_api.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integração com o contexto completo (H2 em memória, perfil "test").
 * O contexto é compartilhado entre as classes, então cada teste cria usuários com e-mail único.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiIntegrationTestSupport {
    protected static final String PASSWORD = "Senha1234";
    protected static final String ADMIN_EMAIL = "admin@test.local";
    protected static final String ADMIN_PASSWORD = "TestAdminPassword123";

    @Autowired
    protected MockMvc mockMvc;

    /** Usuário criado pela API: id, e-mail e token já obtido no login. */
    protected record TestUser(long id, String email, String token) {
        public String bearer() { return "Bearer " + token; }
    }

    protected String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    protected TestUser newUser(String role) throws Exception {
        String email = uniqueEmail(role.toLowerCase());
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Usuário de Teste","email":"%s","password":"%s","role":"%s"}
                                """.formatted(email, PASSWORD, role)))
                .andExpect(status().isCreated())
                .andReturn();
        return new TestUser(longField(result, "$.id"), email, login(email, PASSWORD));
    }

    protected TestUser admin() throws Exception {
        String token = login(ADMIN_EMAIL, ADMIN_PASSWORD);
        MvcResult me = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return new TestUser(longField(me, "$.id"), ADMIN_EMAIL, token);
    }

    protected String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    protected long createService(TestUser provider, String price) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Instalação elétrica","description":"Tomadas e disjuntores","price":%s,"category":"ELETRICA"}
                                """.formatted(price)))
                .andExpect(status().isCreated())
                .andReturn();
        return longField(result, "$.id");
    }

    protected long openRequest(TestUser client, long serviceId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/service-requests")
                        .header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceId":%d,"scheduledAt":"2099-11-10T09:00:00","notes":"Apartamento 302"}
                                """.formatted(serviceId)))
                .andExpect(status().isCreated())
                .andReturn();
        return longField(result, "$.id");
    }

    protected void changeStatus(TestUser actor, long requestId, String newStatus) throws Exception {
        mockMvc.perform(patch("/api/v1/service-requests/" + requestId + "/status")
                        .header("Authorization", actor.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + newStatus + "\"}"))
                .andExpect(status().isOk());
    }

    /** Leva a ordem até COMPLETED pelo caminho feliz da máquina de estados. */
    protected void complete(TestUser provider, long requestId) throws Exception {
        changeStatus(provider, requestId, "ACCEPTED");
        changeStatus(provider, requestId, "IN_PROGRESS");
        changeStatus(provider, requestId, "COMPLETED");
    }

    protected long longField(MvcResult result, String path) throws Exception {
        Number value = JsonPath.read(result.getResponse().getContentAsString(), path);
        return value.longValue();
    }
}
