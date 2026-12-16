package com.gloriane.boatiotbackend.config;

import com.gloriane.boatiotbackend.service.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    // Sees every incoming STOMP message; we only act on CONNECT
    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                throw new MessagingException("Missing token");
            }
            String token = header.substring(7);
            if (!jwtService.isValid(token)) {
                throw new MessagingException("Invalid or expired token");
            }
            try {
                UserDetails user = userDetailsService
                        .loadUserByUsername(jwtService.extractUsername(token));
                accessor.setUser(new UsernamePasswordAuthenticationToken(
                        user, null, user.getAuthorities()));
            } catch (UsernameNotFoundException e) {
                throw new MessagingException("Unknown user");
            }
        }
        return message;
    }
}
