package com.pulsecheck.mapper;

import com.pulsecheck.dto.response.UserResponse;
import com.pulsecheck.entity.User;
import com.pulsecheck.security.AuthenticatedUser;
import org.springframework.stereotype.Component;

/**
 * Pure mapper translating {@link User} domain documents into security principals and response DTOs.
 */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRoles(),
                user.getCreatedAt()
        );
    }

    public AuthenticatedUser toAuthenticatedUser(User user) {
        return new AuthenticatedUser(
                user.getId(),
                user.getEmail(),
                user.getRoles()
        );
    }
}
