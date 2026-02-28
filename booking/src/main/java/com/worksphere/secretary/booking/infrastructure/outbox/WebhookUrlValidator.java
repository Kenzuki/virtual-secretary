package com.worksphere.secretary.booking.infrastructure.outbox;

import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;

/**
 * SSRF-safe URL validator for tenant-supplied webhook URLs.
 * Resolves all DNS addresses and rejects any private/internal IP ranges.
 */
@Component
public class WebhookUrlValidator {

    public void validate(String url) {
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Malformed webhook URL: " + url, e);
        }

        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            throw new IllegalArgumentException("Webhook URL must use http or https scheme, got: " + scheme);
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Webhook URL has no host: " + url);
        }

        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(host);
        } catch (Exception e) {
            throw new IllegalArgumentException("Cannot resolve webhook URL host: " + host, e);
        }

        for (InetAddress address : addresses) {
            if (address.isLoopbackAddress()) {
                throw new IllegalArgumentException("Webhook URL resolves to a loopback address: " + address.getHostAddress());
            }
            if (address.isLinkLocalAddress()) {
                throw new IllegalArgumentException("Webhook URL resolves to a link-local address (SSRF risk): " + address.getHostAddress());
            }
            if (address.isSiteLocalAddress()) {
                throw new IllegalArgumentException("Webhook URL resolves to a private/site-local address (SSRF risk): " + address.getHostAddress());
            }
            if (address.isAnyLocalAddress()) {
                throw new IllegalArgumentException("Webhook URL resolves to a wildcard address: " + address.getHostAddress());
            }
            if (address.isMulticastAddress()) {
                throw new IllegalArgumentException("Webhook URL resolves to a multicast address: " + address.getHostAddress());
            }
        }
    }
}
