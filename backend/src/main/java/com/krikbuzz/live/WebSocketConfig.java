package com.krikbuzz.live;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final Hub hub;

    public WebSocketConfig(Hub hub) { this.hub = hub; }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // The feed is public and read-only and uses no cookies, so any origin may connect.
        registry.addHandler(hub, "/ws").setAllowedOriginPatterns("*");
    }
}
