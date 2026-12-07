package com.marialuiza.pbl_service_hub_api.api.v1;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void exposesRequestIdInMdcOnlyDuringRequest() throws Exception {
        String requestId = UUID.randomUUID().toString();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestIdFilter.HEADER, requestId);
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RequestIdFilter().doFilter(request, response, (servletRequest, servletResponse) ->
                assertThat(MDC.get("requestId")).isEqualTo(requestId));

        assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo(requestId);
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void clearsRequestIdFromMdcWhenDownstreamThrows() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain failingChain = (servletRequest, servletResponse) -> {
            assertThat(MDC.get("requestId")).isNotBlank();
            throw new jakarta.servlet.ServletException("expected");
        };

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                new RequestIdFilter().doFilter(request, response, failingChain))
                .isInstanceOf(jakarta.servlet.ServletException.class);
        assertThat(MDC.get("requestId")).isNull();
    }
}
