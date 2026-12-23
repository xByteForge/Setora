package com.byteforge.setorabackend.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.security.Principal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

@ExtendWith(MockitoExtension.class)
class JwtStompChannelInterceptorTest {

    private static final String TOKEN = "access-token";

    @Mock
    private JwtDecoder jwtDecoder;

    @Mock
    private MessageChannel channel;

    private JwtStompChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new JwtStompChannelInterceptor(jwtDecoder, new JwtAuthenticationConverter());
    }

    // region preSend

    @Test
    void preSend_connectWithValidToken_setsUserNamedBySubject() {
        when(jwtDecoder.decode(TOKEN)).thenReturn(jwt("100"));

        Message<?> result = interceptor.preSend(connect("Bearer " + TOKEN), channel);

        Principal user = SimpMessageHeaderAccessor.getUser(result.getHeaders());
        assertNotNull(user);
        assertEquals("100", user.getName());
    }

    @Test
    void preSend_connectWithoutToken_throwsMessageDeliveryException() {
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(connect(null), channel));
        verifyNoInteractions(jwtDecoder);
    }

    @Test
    void preSend_connectWithoutBearerPrefix_throwsMessageDeliveryException() {
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(connect(TOKEN), channel));
        verifyNoInteractions(jwtDecoder);
    }

    @Test
    void preSend_connectWithInvalidToken_throwsMessageDeliveryException() {
        when(jwtDecoder.decode(TOKEN)).thenThrow(new BadJwtException("expired"));

        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(connect("Bearer " + TOKEN), channel));
    }

    @Test
    void preSend_subscribeToOwnQueue_passesMessage() {
        Message<?> message = subscribe("/user/queue/notifications");

        assertSame(message, interceptor.preSend(message, channel));
    }

    @Test
    void preSend_subscribeToSharedDestination_throwsMessageDeliveryException() {
        assertThrows(
                MessageDeliveryException.class,
                () -> interceptor.preSend(subscribe("/queue/notifications-user123"), channel));
    }

    @Test
    void preSend_otherCommand_passesMessage() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.DISCONNECT);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertSame(message, interceptor.preSend(message, channel));
        verifyNoInteractions(jwtDecoder);
    }

    // endregion

    // region helpers

    private Message<byte[]> connect(String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (authorization != null) {
            accessor.addNativeHeader("Authorization", authorization);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Message<byte[]> subscribe(String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setSubscriptionId("0");
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private Jwt jwt(String subject) {
        return Jwt.withTokenValue(TOKEN)
                .header("alg", "HS256")
                .subject(subject)
                .claim("role", "CLIENT")
                .build();
    }

    // endregion
}
