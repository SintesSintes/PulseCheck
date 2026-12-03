package com.pulsecheck.service.engine;

import com.pulsecheck.config.EngineProperties;
import com.pulsecheck.exception.InvalidUrlException;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

import java.net.InetAddress;
import java.net.UnknownHostException;

class SsrfProtectionGuardTest {

    @Test
    void shouldAllowPrivateAddressesWhenPolicyAllowsPrivateNetworks() {
        EngineProperties props = new EngineProperties(true, true, 5000L, 20, 5000L);
        SsrfProtectionGuard guard = new SsrfProtectionGuard(props, host -> {
            throw new AssertionError("No debe resolver DNS cuando allowPrivateNetworks=true");
        });

        StepVerifier.create(guard.verifyAllowed("http://127.0.0.1:8080/health"))
                .verifyComplete();
    }

    @Test
    void shouldAllowPublicIpWhenPrivateNetworksBlocked() {
        EngineProperties props = new EngineProperties(true, false, 5000L, 20, 5000L);
        SsrfProtectionGuard guard = new SsrfProtectionGuard(
                props,
                host -> new InetAddress[]{InetAddress.getByAddress(host, new byte[]{93, (byte) 184, (byte) 216, 34})}
        );

        StepVerifier.create(guard.verifyAllowed("https://example.com/health"))
                .verifyComplete();
    }

    @Test
    void shouldBlockLoopbackPrivateMetadataAndCgnatAddresses() {
        EngineProperties props = new EngineProperties(true, false, 5000L, 20, 5000L);

        byte[][] restrictedIps = {
                {127, 0, 0, 1},
                {10, 0, 0, 5},
                {(byte) 172, 16, 0, 1},
                {(byte) 192, (byte) 168, 1, 10},
                {(byte) 169, (byte) 254, (byte) 169, (byte) 254},
                {100, 64, 0, 1},
                {0, 0, 0, 0}
        };

        for (byte[] ip : restrictedIps) {
            SsrfProtectionGuard guard = new SsrfProtectionGuard(
                    props,
                    host -> new InetAddress[]{InetAddress.getByAddress(host, ip)}
            );
            StepVerifier.create(guard.verifyAllowed("https://internal.example.com"))
                    .expectError(InvalidUrlException.class)
                    .verify();
        }
    }

    @Test
    void shouldRejectWhenHostCannotBeResolved() {
        EngineProperties props = new EngineProperties(true, false, 5000L, 20, 5000L);
        SsrfProtectionGuard guard = new SsrfProtectionGuard(props, host -> {
            throw new UnknownHostException(host);
        });

        StepVerifier.create(guard.verifyAllowed("https://nonexistent.invalid"))
                .expectError(InvalidUrlException.class)
                .verify();
    }
}
