package com.pulsecheck.dto.response;

import com.pulsecheck.entity.Role;

import java.time.Instant;
import java.util.Set;

public record UserResponse(
                String id,
                String email,
                String fullName,
                Set<Role> roles,
                Instant createdAt) {
}
