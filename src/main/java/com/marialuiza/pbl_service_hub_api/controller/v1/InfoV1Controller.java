package com.marialuiza.pbl_service_hub_api.controller.v1;

import org.springframework.beans.factory.annotation.Value;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Tag(name = "Operação")
public class InfoV1Controller {
    private final String version;

    public InfoV1Controller(@Value("${app.version:1.0.0}") String version) { this.version = version; }

    @GetMapping("/api/v1/info")
    @Operation(summary = "Status e versão da API")
    public Map<String, String> info() {
        return Map.of("status", "UP", "version", version, "message", "ServiceHub API");
    }
}
