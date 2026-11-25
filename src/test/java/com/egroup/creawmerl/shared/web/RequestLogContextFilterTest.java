package com.egroup.creawmerl.shared.web;

import com.egroup.creawmerl.shared.config.LoggingConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestLogContextFilterTest {

    private final RequestLogContextFilter filter = new RequestLogContextFilter(new LoggingConfig());

    @Test
    @DisplayName("keeps a safe X-Request-Id for the request's log lines and echoes it")
    void keepsCallerRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/participants");
        request.addHeader(RequestLogContextFilter.REQUEST_ID_HEADER, "app-7f3c2a91");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> seen = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> seen.set(MDC.get(RequestLogContextFilter.REQUEST_ID)));

        assertThat(seen.get()).isEqualTo("app-7f3c2a91");
        assertThat(response.getHeader(RequestLogContextFilter.REQUEST_ID_HEADER)).isEqualTo("app-7f3c2a91");
    }

    @Test
    @DisplayName("replaces an unsafe X-Request-Id with a new one")
    void replacesUnsafeRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/participants");
        request.addHeader(RequestLogContextFilter.REQUEST_ID_HEADER, "bad id\nforged=line");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(RequestLogContextFilter.REQUEST_ID_HEADER))
                .isNotEqualTo("bad id\nforged=line")
                .matches("[0-9a-f-]{36}");
    }

    @Test
    @DisplayName("clears the log context after the request, so a pooled thread starts clean")
    void clearsContextAfterwards() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/participants");

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> MDC.put(RequestLogContextFilter.USER_ID, "4"));

        assertThat(MDC.get(RequestLogContextFilter.REQUEST_ID)).isNull();
        assertThat(MDC.get(RequestLogContextFilter.USER_ID)).isNull();
    }
}
