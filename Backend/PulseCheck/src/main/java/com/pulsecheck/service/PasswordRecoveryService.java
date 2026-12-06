package com.pulsecheck.service;

import com.pulsecheck.dto.request.ForgotPasswordRequest;
import com.pulsecheck.dto.request.ResetPasswordRequest;
import com.pulsecheck.dto.response.MessageResponse;
import reactor.core.publisher.Mono;

public interface PasswordRecoveryService {

    Mono<MessageResponse> requestPasswordReset(ForgotPasswordRequest request);

    Mono<MessageResponse> resetPassword(ResetPasswordRequest request);
}
