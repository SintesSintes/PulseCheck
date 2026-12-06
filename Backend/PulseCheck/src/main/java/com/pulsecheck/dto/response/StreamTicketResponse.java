package com.pulsecheck.dto.response;

public record StreamTicketResponse(
        String ticket,
        long expiresInSeconds
) {
}
