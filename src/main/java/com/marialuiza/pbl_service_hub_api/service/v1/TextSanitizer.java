package com.marialuiza.pbl_service_hub_api.service.v1;

public final class TextSanitizer {
    private TextSanitizer() {
    }

    public static String escapeHtml(String value) {
        if (value == null) return null;
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#x27;");
    }
}
