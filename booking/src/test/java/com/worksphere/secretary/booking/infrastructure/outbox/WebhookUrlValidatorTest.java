package com.worksphere.secretary.booking.infrastructure.outbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookUrlValidatorTest {

    private WebhookUrlValidator validator;

    @BeforeEach
    void setUp() {
        validator = new WebhookUrlValidator();
    }

    @Test
    void publicIpUrl_doesNotThrow() {
        // Use a literal public IP to avoid DNS lookup in unit tests (1.1.1.1 = Cloudflare)
        assertThatCode(() -> validator.validate("http://1.1.1.1/hook"))
                .doesNotThrowAnyException();
    }

    @Test
    void localhost_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("http://localhost/hook"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void loopbackIp_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("http://127.0.0.1/hook"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rfc1918_classA_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("http://10.0.0.1/hook"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rfc1918_classC_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("http://192.168.1.1/hook"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rfc1918_classB_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("http://172.16.0.1/hook"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void awsMetadataEndpoint_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("http://169.254.169.254/latest/meta-data"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ftpScheme_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("ftp://1.1.1.1/hook"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http or https");
    }

    @Test
    void malformedUrl_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate("not-a-url"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
