package com.byteforge.setorabackend.security;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;

/**
 * Authenticates WebSocket (STOMP) clients with the same access token as the REST API.
 * Browsers cannot set headers on the WebSocket handshake, so the token is sent in the STOMP CONNECT frame:
 * {@code Authorization: Bearer <accessToken>}. The principal name is the user id (the token subject), which is
 * what user destinations ({@code /user/queue/...}) are resolved by.
 */
@Component
@RequiredArgsConstructor
public class JwtStompChannelInterceptor implements ChannelInterceptor {

    private static final String BEARER = "Bearer ";
    private static final String USER_QUEUES = "/user/queue/";

    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter jwtAuthenticationConverter;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        switch (accessor.getCommand()) {
            case CONNECT -> accessor.setUser(authenticate(message, accessor));
            // a client may only listen to its own queues, never to another user's or a shared destination
            case SUBSCRIBE -> {
                String destination = accessor.getDestination();
                if (destination == null || !destination.startsWith(USER_QUEUES)) {
                    throw new MessageDeliveryException(message, "Only " + USER_QUEUES + "* can be subscribed");
                }
            }
            default -> {}
        }
        return message;
    }

    private AbstractAuthenticationToken authenticate(Message<?> message, StompHeaderAccessor accessor) {
        String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER)) {
            throw new MessageDeliveryException(message, "Missing access token");
        }

        try {
            Jwt jwt = jwtDecoder.decode(header.substring(BEARER.length()));
            return jwtAuthenticationConverter.convert(jwt);
        } catch (JwtException e) {
            throw new MessageDeliveryException(message, "Invalid access token", e);
        }
    }
}
