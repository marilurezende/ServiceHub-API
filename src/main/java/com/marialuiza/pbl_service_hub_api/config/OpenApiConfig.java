package com.marialuiza.pbl_service_hub_api.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Documentação OpenAPI (Swagger UI em /docs, especificação em /api-docs).
 * <p>
 * Os status codes de cada rota seguem a tabela da seção 6 do Mapa e ficam declarados em um só lugar
 * ({@link #CONTRACT}). Os erros são documentados com o schema ProblemDetail e exemplos reais.
 * Rotas públicas não exibem o cadeado; as demais usam o esquema bearer JWT (botão Authorize).
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "ServiceHub API",
                version = "1.2.0",
                description = "API versionada para usuários, serviços, ordens de serviço e avaliações. "
                        + "Erros seguem o formato ProblemDetail (RFC 9457) com o prefixo urn:servicehub:problem:."
        ),
        security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {

    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String PREFIX = "urn:servicehub:problem:";

    /** Entrada da tabela da seção 6: rota pública?, código de sucesso, códigos de erro e o tipo de 409. */
    record Contract(boolean publicRoute, String success, List<String> errors, String conflictType) {
        static Contract open(String success, String... errors) { return new Contract(true, success, List.of(errors), "business-rule"); }
        static Contract secured(String success, String... errors) { return new Contract(false, success, List.of(errors), "business-rule"); }
        Contract conflict(String type) { return new Contract(publicRoute, success, errors, type); }
    }

    static final Map<String, Contract> CONTRACT = new LinkedHashMap<>();

    static {
        // 6.1 Autenticação
        CONTRACT.put("POST /api/v1/auth/register", Contract.open("201", "400", "409").conflict("email-already-exists"));
        CONTRACT.put("POST /api/v1/auth/login", Contract.open("200", "400", "401"));
        CONTRACT.put("GET /api/v1/auth/me", Contract.secured("200", "401"));
        // 6.2 Usuários
        CONTRACT.put("GET /api/v1/users", Contract.secured("200", "401", "403"));
        CONTRACT.put("GET /api/v1/users/{id}", Contract.secured("200", "401", "403", "404"));
        CONTRACT.put("PUT /api/v1/users/{id}", Contract.secured("200", "400", "401", "403", "404"));
        CONTRACT.put("DELETE /api/v1/users/{id}", Contract.secured("204", "401", "403", "404", "409"));
        CONTRACT.put("PATCH /api/v1/users/{id}/role", Contract.secured("200", "400", "401", "403", "404", "409"));
        CONTRACT.put("PATCH /api/v1/users/{id}/active", Contract.secured("200", "400", "401", "403", "404", "409"));
        // 6.3 Serviços
        CONTRACT.put("GET /api/v1/services", Contract.open("200", "400"));
        CONTRACT.put("GET /api/v1/services/{id}", Contract.open("200", "404"));
        CONTRACT.put("POST /api/v1/services", Contract.secured("201", "400", "401", "403"));
        CONTRACT.put("PUT /api/v1/services/{id}", Contract.secured("200", "400", "401", "403", "404", "409"));
        CONTRACT.put("DELETE /api/v1/services/{id}", Contract.secured("204", "401", "403", "404", "409"));
        CONTRACT.put("GET /api/v1/services/{id}/reviews", Contract.open("200", "404"));
        // 6.4 Ordens de serviço
        CONTRACT.put("POST /api/v1/service-requests", Contract.secured("201", "400", "401", "403", "404", "409"));
        CONTRACT.put("GET /api/v1/service-requests", Contract.secured("200", "400", "401"));
        CONTRACT.put("GET /api/v1/service-requests/{id}", Contract.secured("200", "401", "403", "404"));
        CONTRACT.put("PATCH /api/v1/service-requests/{id}/status",
                Contract.secured("200", "400", "401", "403", "404", "409").conflict("invalid-transition"));
        CONTRACT.put("POST /api/v1/service-requests/{id}/reviews", Contract.secured("201", "400", "401", "403", "404", "409"));
        // 6.5 Avaliações e operação
        CONTRACT.put("GET /api/v1/reviews/{id}", Contract.open("200", "404"));
        CONTRACT.put("GET /api/v1/info", Contract.open("200"));
    }

    @Bean
    OpenApiCustomizer serviceHubContractCustomizer() {
        return openApi -> {
            if (openApi.getComponents() == null) openApi.setComponents(new Components());
            openApi.getComponents().addSchemas("ProblemDetail", problemSchema());
            if (openApi.getPaths() == null) return;
            openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
                Contract contract = CONTRACT.get(method.name() + " " + path);
                if (contract != null) apply(contract, method, operation);
            }));
        };
    }

    private static void apply(Contract contract, PathItem.HttpMethod method, Operation operation) {
        if (contract.publicRoute()) {
            operation.setSecurity(List.of()); // sem cadeado no Swagger
        }
        ApiResponses responses = operation.getResponses() == null ? new ApiResponses() : operation.getResponses();
        ApiResponse ok = responses.get("200");
        if (!"200".equals(contract.success())) {
            responses.remove("200");
            ApiResponse success = ok == null ? new ApiResponse() : ok;
            if ("201".equals(contract.success())) {
                success.setDescription("Criado. O header Location aponta para o novo recurso.");
            } else if ("204".equals(contract.success())) {
                success.setDescription("Removido (exclusão lógica), sem corpo.");
                success.setContent(null);
            }
            responses.addApiResponse(contract.success(), success);
        } else if (ok != null) {
            ok.setDescription("Sucesso");
        }
        for (String code : contract.errors()) {
            responses.addApiResponse(code, errorResponse(code, contract.conflictType(), method));
        }
        operation.setResponses(responses);
    }

    private static ApiResponse errorResponse(String code, String conflictType, PathItem.HttpMethod method) {
        String type = switch (code) {
            case "400" -> "validation-error";
            case "401" -> "unauthorized";
            case "403" -> "forbidden";
            case "404" -> "not-found";
            case "409" -> conflictType;
            default -> "internal-error";
        };
        String description = switch (code) {
            case "400" -> "Dados inválidos (campo, JSON malformado ou enum desconhecido)";
            case "401" -> "Sem token, token inválido/expirado ou usuário desativado";
            case "403" -> "Autenticado, mas sem permissão (papel errado ou recurso de outra pessoa)";
            case "404" -> "Recurso inexistente";
            case "409" -> switch (conflictType) {
                case "email-already-exists" -> "E-mail já cadastrado";
                case "invalid-transition" -> "Transição de status não permitida";
                default -> "Regra de negócio violada";
            };
            default -> "Erro";
        };
        Example example = new Example().value(exampleBody(Integer.parseInt(code), type, method));
        MediaType media = new MediaType()
                .schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"))
                .addExamples(type, example);
        return new ApiResponse().description(description).content(new Content().addMediaType(PROBLEM_JSON, media));
    }

    private static Map<String, Object> exampleBody(int status, String type, PathItem.HttpMethod method) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", PREFIX + type);
        body.put("title", switch (type) {
            case "validation-error" -> "Dados inválidos";
            case "unauthorized" -> "Não autenticado";
            case "forbidden" -> "Acesso negado";
            case "not-found" -> "Recurso não encontrado";
            case "email-already-exists" -> "E-mail já cadastrado";
            case "invalid-transition" -> "Transição de status inválida";
            default -> "Regra de negócio violada";
        });
        body.put("status", status);
        body.put("detail", switch (type) {
            case "validation-error" -> "Um ou mais campos estão inválidos.";
            case "unauthorized" -> "Autenticação necessária.";
            case "forbidden" -> "Seu papel não permite esta operação.";
            case "not-found" -> "Recurso não encontrado.";
            case "email-already-exists" -> "Já existe uma conta com este e-mail.";
            case "invalid-transition" -> "Não é possível mudar de COMPLETED para PENDING.";
            default -> "Serviço possui ordens de serviço em andamento.";
        });
        body.put("instance", "/api/v1/...");
        body.put("timestamp", "2026-11-05T17:30:12Z");
        if (status == 400 && method != PathItem.HttpMethod.GET) {
            body.put("errors", List.of(Map.of("field", "price", "message", "deve ser maior que ou igual à 0.01")));
        }
        return body;
    }

    @SuppressWarnings("rawtypes")
    private static Schema problemSchema() {
        Schema<?> fieldError = new ObjectSchema()
                .addProperty("field", new StringSchema())
                .addProperty("message", new StringSchema());
        return new ObjectSchema()
                .description("Erro no formato ProblemDetail (RFC 9457)")
                .addProperty("type", new StringSchema().example(PREFIX + "validation-error"))
                .addProperty("title", new StringSchema().example("Dados inválidos"))
                .addProperty("status", new IntegerSchema().example(400))
                .addProperty("detail", new StringSchema().example("Um ou mais campos estão inválidos."))
                .addProperty("instance", new StringSchema().example("/api/v1/services"))
                .addProperty("timestamp", new StringSchema().format("date-time").example("2026-11-05T17:30:12Z"))
                .addProperty("errors", new ArraySchema().items(fieldError)
                        .description("Presente nos erros de validação (400)"));
    }
}
