package com.marialuiza.pbl_service_hub_api;

import com.marialuiza.pbl_service_hub_api.support.ApiIntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Convenções do contrato (seção 5): paginação, ProblemDetail, X-Request-Id, CORS, OpenAPI
 * e "nenhum 500 para erro do cliente".
 */
class ApiContractTest extends ApiIntegrationTestSupport {

    @Test
    @DisplayName("X-Request-Id válido é devolvido e CORS libera http://localhost:5173")
    void requestIdAndCors() throws Exception {
        String requestId = UUID.randomUUID().toString();
        mockMvc.perform(get("/api/v1/services")
                        .header("X-Request-Id", requestId)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", requestId))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Expose-Headers", containsString("Location")));

        mockMvc.perform(options("/api/v1/services")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "PATCH")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Methods", containsString("PATCH")));
    }

    @Test
    @DisplayName("Listagens paginadas: padrão 20 e size=500 devolve no máximo 100")
    void paginationLimits() throws Exception {
        mockMvc.perform(get("/api/v1/services"))
                .andExpect(jsonPath("$.page.size").value(20));
        mockMvc.perform(get("/api/v1/users?size=500").header("Authorization", admin().bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
    }

    @Test
    @DisplayName("Erro de validação: 400 ProblemDetail com lista errors e mensagens em português")
    void validationErrorFormat() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"","email":"nao-e-email","password":"fraca","role":"CLIENT"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:validation-error"))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.instance").value("/api/v1/auth/register"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.errors[?(@.field == 'email')]").exists())
                .andExpect(jsonPath("$.errors[*].message", org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.not(containsString("must")))));
    }

    @Test
    @DisplayName("Enum desconhecido no corpo: 400 com os valores aceitos no detail")
    void unknownEnumListsAcceptedValues() throws Exception {
        TestUser provider = newUser("PROVIDER");
        mockMvc.perform(post("/api/v1/services").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Categoria antiga","price":80.00,"category":"HIDRAULICA"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("ENCANAMENTO")))
                .andExpect(jsonPath("$.errors[0].field").value("category"));
    }

    @Test
    @DisplayName("Erros do cliente nunca viram 500: método não suportado 405, Content-Type 415, sort inválido 400")
    void clientErrorsAreNever500() throws Exception {
        TestUser provider = newUser("PROVIDER");
        mockMvc.perform(delete("/api/v1/auth/login").header("Authorization", provider.bearer()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mockMvc.perform(post("/api/v1/services").header("Authorization", provider.bearer())
                        .contentType(MediaType.TEXT_PLAIN).content("title=x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mockMvc.perform(get("/api/v1/services?sort=campoQueNaoExiste,desc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:validation-error"));
        mockMvc.perform(post("/api/v1/services").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{json quebrado"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Papel errado é barrado pelo @PreAuthorize com 403 ProblemDetail")
    void preAuthorizeReturnsProblemDetail() throws Exception {
        TestUser client = newUser("CLIENT");
        mockMvc.perform(post("/api/v1/services").header("Authorization", client.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Serviço","price":10.00,"category":"ELETRICA"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:servicehub:problem:forbidden"));
        mockMvc.perform(get("/api/v1/users").header("Authorization", client.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Categorias seguem o enum oficial de 21 valores")
    void officialCategories() throws Exception {
        TestUser provider = newUser("PROVIDER");
        mockMvc.perform(post("/api/v1/services").header("Authorization", provider.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Reparo hidráulico","price":80.00,"category":"ENCANAMENTO"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/services/")))
                .andExpect(jsonPath("$.category").value("ENCANAMENTO"));
    }

    @Test
    @DisplayName("OpenAPI em /api-docs documenta status codes, ProblemDetail e rotas públicas sem cadeado")
    void openApiDocumentsContract() throws Exception {
        mockMvc.perform(get("/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/auth/register'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/register'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/services/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/services'].get.security", hasSize(0)))
                .andExpect(jsonPath("$.components.schemas.ProblemDetail").exists());
        mockMvc.perform(get("/docs")).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("Rotas antigas sem versão continuam fechadas e /info é público")
    void legacyRoutesClosedAndInfoPublic() throws Exception {
        mockMvc.perform(get("/api/users").header("Authorization", admin().bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OK"));
    }
}
