package com.pulsecheck.service.engine;

import com.pulsecheck.config.EngineProperties;
import com.pulsecheck.exception.InvalidUrlException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

@Component
public class SsrfProtectionGuard {

    @FunctionalInterface
    interface HostResolver {
        InetAddress[] resolveAll(String host) throws UnknownHostException;
    }

    private final EngineProperties engineProperties;
    private final HostResolver hostResolver;

    @Autowired
    public SsrfProtectionGuard(EngineProperties engineProperties) {
        this(engineProperties, InetAddress::getAllByName);
    }

    SsrfProtectionGuard(EngineProperties engineProperties, HostResolver hostResolver) {
        this.engineProperties = engineProperties;
        this.hostResolver = hostResolver;
    }

    public Mono<Void> verifyAllowed(String url) {
        if (engineProperties.allowPrivateNetworks()) {
            return Mono.empty();
        }

        return Mono.fromCallable(() -> {
                    String host = extractHost(url);
                    InetAddress[] addresses = hostResolver.resolveAll(host);
                    if (addresses.length == 0) {
                        throw new InvalidUrlException("No se pudo resolver el host del monitor");
                    }
                    for (InetAddress address : addresses) {
                        if (isRestrictedAddress(address)) {
                            throw new InvalidUrlException("Destino bloqueado por política de seguridad SSRF");
                        }
                    }
                    return true;
                })
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorMap(UnknownHostException.class, ex -> new InvalidUrlException("No se pudo resolver el host del monitor"))
                .then();
    }

    static boolean isRestrictedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }

        byte[] bytes = address.getAddress();
        if (bytes.length == 4) {
            int firstOctet = bytes[0] & 0xFF;
            int secondOctet = bytes[1] & 0xFF;
            return firstOctet == 100 && secondOctet >= 64 && secondOctet <= 127;
        }
        if (bytes.length == 16) {
            int firstByte = bytes[0] & 0xFF;
            return (firstByte & 0xFE) == 0xFC;
        }
        return false;
    }

    private String extractHost(String url) {
        try {
            String host = URI.create(url).getHost();
            if (host == null || host.isBlank()) {
                throw new InvalidUrlException("La URL del monitor no contiene un host válido");
            }
            return host;
        } catch (IllegalArgumentException ex) {
            throw new InvalidUrlException("La URL del monitor no es válida");
        }
    }
}
