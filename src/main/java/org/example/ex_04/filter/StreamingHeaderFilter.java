package org.example.ex_04.filter;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
public class StreamingHeaderFilter implements WebFilter {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // Register a callback to add the header before headers are committed to the client
        exchange.getResponse().beforeCommit(() -> {
            var headers = exchange.getResponse().getHeaders();
            var contentType = headers.getContentType();
            
            // Check if the response content type is text/event-stream (SSE)
            if (contentType != null && contentType.includes(MediaType.TEXT_EVENT_STREAM)) {
                headers.add("X-Accel-Buffering", "no");
            }
            return Mono.empty();
        });
        
        return chain.filter(exchange);
    }
}
