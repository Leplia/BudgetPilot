package org.budget.commonaudit.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.budget.commonaudit.grpc.RequestIds;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * requestId из заголовка X-Request-Id (его ставит шлюз) кладётся в MDC: он попадает в каждую строку лога,
 * в метаданные исходящих gRPC-вызовов и в заголовки событий Kafka. Так один запрос пользователя
 * прослеживается по логам всех сервисов.
 */
public class RequestIdFilter extends OncePerRequestFilter implements Ordered {

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE; // раньше Spring Security, чтобы requestId был и в логах отказов
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = request.getHeader(RequestIds.HEADER_NAME);
        MDC.put(RequestIds.MDC_KEY, requestId == null || requestId.isBlank() ? RequestIds.newId() : requestId);
        response.setHeader(RequestIds.HEADER_NAME, MDC.get(RequestIds.MDC_KEY));
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(RequestIds.MDC_KEY);
        }
    }
}
