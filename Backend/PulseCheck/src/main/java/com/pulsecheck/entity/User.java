package com.pulsecheck.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "users")
public class User {

    @Id
    private String id;

    private String email;

    private String passwordHash;

    private String fullName;

    private Set<Role> roles;

    private boolean enabled;

    private Instant createdAt;

    private Instant updatedAt;

    public static User createNew(String normalizedEmail, String passwordHash, String fullName, Instant now) {
        Objects.requireNonNull(normalizedEmail, "normalizedEmail must not be null");
        Objects.requireNonNull(passwordHash, "passwordHash must not be null");
        Objects.requireNonNull(fullName, "fullName must not be null");
        Objects.requireNonNull(now, "now must not be null");

        return User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordHash)
                .fullName(fullName.trim())
                .roles(Set.of(Role.ROLE_USER))
                .enabled(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    public User withUpdatedPassword(String newPasswordHash, Instant now) {
        Objects.requireNonNull(newPasswordHash, "newPasswordHash must not be null");
        Objects.requireNonNull(now, "now must not be null");

        return User.builder()
                .id(this.id)
                .email(this.email)
                .passwordHash(newPasswordHash)
                .fullName(this.fullName)
                .roles(this.roles)
                .enabled(this.enabled)
                .createdAt(this.createdAt)
                .updatedAt(now)
                .build();
    }
}
