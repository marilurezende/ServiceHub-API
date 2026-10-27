package com.marialuiza.pbl_service_hub_api.api.v1;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.lang.reflect.Method;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Converte toda exceção em {@code application/problem+json} (RFC 9457) com
 * type, title, status, detail, instance e timestamp. Erros causados pelo cliente
 * nunca viram 500; só exceções realmente inesperadas chegam ao handler genérico.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE) // vence o handler padrão do Spring Boot, garantindo sempre o mesmo formato de erro
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String TYPE_PREFIX = "urn:servicehub:problem:";

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> handleApiException(ApiException exception, HttpServletRequest request) {
        return problem(exception.getStatus(), exception.getProblemType(), exception.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        ProblemDetail detail = create(HttpStatus.BAD_REQUEST, "validation-error",
                "Um ou mais campos estão inválidos.", request);
        List<Map<String, String>> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(ApiExceptionHandler::fieldError)
                .toList();
        detail.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(detail);
    }

    /** JSON malformado ou enum desconhecido no corpo: 400 e, para enum, a lista de valores aceitos no detail. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> handleMalformedJson(HttpMessageNotReadableException exception, HttpServletRequest request) {
        Class<?> enumType = findEnumTargetType(exception);
        if (enumType == null) {
            return problem(HttpStatus.BAD_REQUEST, "validation-error", "JSON malformado ou com tipo de valor inválido.", request);
        }
        String field = findFieldName(exception);
        String accepted = enumValues(enumType);
        String message = (field == null ? "Valor inválido." : "Valor inválido para o campo " + field + ".")
                + " Valores aceitos: " + accepted + ".";
        ProblemDetail detail = create(HttpStatus.BAD_REQUEST, "validation-error", message, request);
        if (field != null) {
            detail.setProperty("errors", List.of(Map.of("field", field, "message", "valores aceitos: " + accepted)));
        }
        return ResponseEntity.badRequest().body(detail);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ProblemDetail> handleParameterTypeMismatch(MethodArgumentTypeMismatchException exception,
                                                              HttpServletRequest request) {
        String message = "Parâmetro inválido: " + exception.getName() + ".";
        Class<?> requiredType = exception.getRequiredType();
        if (requiredType != null && requiredType.isEnum()) {
            message += " Valores aceitos: " + enumValues(requiredType) + ".";
        }
        return problem(HttpStatus.BAD_REQUEST, "validation-error", message, request);
    }

    /** {@code ?sort=campoInexistente} é erro do cliente, não 500. */
    @ExceptionHandler(PropertyReferenceException.class)
    ResponseEntity<ProblemDetail> handleInvalidSort(PropertyReferenceException exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "validation-error",
                "Campo de ordenação inválido: " + exception.getPropertyName() + ".", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ProblemDetail> handleMissingRoute(NoResourceFoundException exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "not-found", "Rota não encontrada.", request);
    }

    /** Negações do {@code @PreAuthorize} (AuthorizationDeniedException é subclasse de AccessDeniedException). */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, "forbidden", "Seu papel não permite esta operação.", request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException exception, HttpServletRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, "unauthorized", "Autenticação necessária.", request);
    }

    /** Violação de constraint do banco (ex.: duas avaliações simultâneas da mesma ordem). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> handleConstraint(DataIntegrityViolationException exception, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "business-rule", "A operação viola uma restrição do banco de dados.", request);
    }

    /**
     * Demais exceções. As exceções padrão do Spring MVC (405 método não suportado, 415 Content-Type,
     * parâmetro obrigatório ausente, validação de parâmetros...) implementam {@link ErrorResponse} e
     * já sabem o próprio status: são devolvidas com ele. Só o que sobrar é tratado como 500.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception exception, HttpServletRequest request) {
        if (exception instanceof ErrorResponse errorResponse && errorResponse.getStatusCode().is4xxClientError()) {
            HttpStatusCode status = errorResponse.getStatusCode();
            String detail = errorResponse.getBody().getDetail();
            return ResponseEntity.status(status)
                    .headers(errorResponse.getHeaders())
                    .body(create(status, typeFor(status), detail == null ? "Requisição inválida." : detail, request));
        }
        String requestId = (String) request.getAttribute(RequestIdFilter.HEADER);
        if (requestId == null) requestId = request.getHeader(RequestIdFilter.HEADER);
        log.error("Erro inesperado na requisição; requestId={}", requestId, exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error",
                "Erro inesperado. Informe o X-Request-Id " + requestId + " ao suporte.", request);
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatusCode status, String type, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(create(status, type, message, request));
    }

    private ProblemDetail create(HttpStatusCode status, String type, String message, HttpServletRequest request) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, message);
        detail.setType(URI.create(TYPE_PREFIX + type));
        detail.setTitle(title(status, type));
        detail.setInstance(URI.create(request.getRequestURI()));
        detail.setProperty("timestamp", Instant.now());
        return detail;
    }

    private static String typeFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "validation-error";
            case 401 -> "unauthorized";
            case 403 -> "forbidden";
            case 404 -> "not-found";
            case 405 -> "method-not-allowed";
            case 406 -> "not-acceptable";
            case 415 -> "unsupported-media-type";
            default -> "client-error";
        };
    }

    private static Map<String, String> fieldError(FieldError error) {
        return Map.of("field", error.getField(), "message",
                error.getDefaultMessage() == null ? "valor inválido" : error.getDefaultMessage());
    }

    private static String title(HttpStatusCode status, String type) {
        return switch (type) {
            case "validation-error" -> "Dados inválidos";
            case "unauthorized" -> "Não autenticado";
            case "forbidden" -> "Acesso negado";
            case "not-found" -> "Recurso não encontrado";
            case "invalid-transition" -> "Transição de status inválida";
            case "email-already-exists" -> "E-mail já cadastrado";
            case "business-rule" -> "Regra de negócio violada";
            case "method-not-allowed" -> "Método não permitido";
            case "unsupported-media-type" -> "Tipo de conteúdo não suportado";
            case "internal-error" -> "Erro interno";
            default -> status instanceof HttpStatus known ? known.getReasonPhrase() : "Erro";
        };
    }

    private static String enumValues(Class<?> enumType) {
        return Arrays.stream(enumType.getEnumConstants()).map(Object::toString).collect(Collectors.joining(", "));
    }

    /**
     * Procura, na cadeia de causas, a exceção de formato inválido do Jackson e devolve o tipo de destino
     * se ele for um enum. Usa reflexão para funcionar tanto com Jackson 2 quanto com Jackson 3.
     */
    private static Class<?> findEnumTargetType(Throwable exception) {
        for (Throwable t = exception; t != null; t = t.getCause()) {
            Object target = invoke(t, "getTargetType");
            if (target instanceof Class<?> type && type.isEnum()) {
                return type;
            }
        }
        return null;
    }

    private static String findFieldName(Throwable exception) {
        for (Throwable t = exception; t != null; t = t.getCause()) {
            Object path = invoke(t, "getPath");
            if (path instanceof List<?> references && !references.isEmpty()) {
                Object last = references.get(references.size() - 1);
                Object name = invoke(last, "getPropertyName");
                if (name == null) name = invoke(last, "getFieldName");
                if (name instanceof String field && !field.isBlank()) return field;
            }
        }
        return null;
    }

    private static Object invoke(Object target, String methodName) {
        try {
            Method method = target.getClass().getMethod(methodName);
            return method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
