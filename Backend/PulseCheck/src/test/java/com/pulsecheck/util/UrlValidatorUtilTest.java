package com.pulsecheck.util;

import com.pulsecheck.exception.InvalidUrlException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlValidatorUtilTest {

    @Test
    void shouldNormalizeSchemeAndHostToLowercaseAndTrim() {
        String normalized = UrlValidatorUtil.validateAndNormalize("  HTTPS://API.GitHub.COM:8443/health?check=true  ");
        assertThat(normalized).isEqualTo("https://api.github.com:8443/health?check=true");
    }

    @Test
    void shouldStripDefaultPortsAndRootTrailingSlash() {
        assertThat(UrlValidatorUtil.validateAndNormalize("https://api.github.com:443/"))
                .isEqualTo("https://api.github.com");
        assertThat(UrlValidatorUtil.validateAndNormalize("http://example.com:80/status"))
                .isEqualTo("http://example.com/status");
        assertThat(UrlValidatorUtil.validateAndNormalize("https://api.github.com/"))
                .isEqualTo("https://api.github.com");
    }

    @Test
    void shouldPreserveNonDefaultPorts() {
        assertThat(UrlValidatorUtil.validateAndNormalize("http://example.com:443/status"))
                .isEqualTo("http://example.com:443/status");
        assertThat(UrlValidatorUtil.validateAndNormalize("https://example.com:80/status"))
                .isEqualTo("https://example.com:80/status");
    }

    @Test
    void shouldAcceptHttpUrlWithoutExplicitPort() {
        String normalized = UrlValidatorUtil.validateAndNormalize("http://localhost/api/health");
        assertThat(normalized).isEqualTo("http://localhost/api/health");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "ftp://files.example.com/data",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "api.github.com/status",
            "https://user:pass@api.github.com/status",
            "https:///missing-host",
            "http://invalid host/path",
            "https://example.com:0/test",
            "https://example.com:70000/test"
    })
    void shouldRejectInvalidOrUnsafeUrls(String rawUrl) {
        assertThatThrownBy(() -> UrlValidatorUtil.validateAndNormalize(rawUrl))
                .isInstanceOf(InvalidUrlException.class);
    }
}
