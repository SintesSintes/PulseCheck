package com.pulsecheck.security;

public interface TokenProvider {

    IssuedAccessToken issueAccessToken(AuthenticatedUser user);

    AccessTokenClaims parseAndValidate(String rawToken);
}
