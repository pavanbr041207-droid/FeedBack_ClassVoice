package com.classvoice.demo;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Builds the public addresses of demo pages. Set classvoice.public-base-url to fix them behind a proxy. */
@Component
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoLinks {

    private final String baseUrl;

    public DemoLinks(@Value("${classvoice.public-base-url:}") String baseUrl) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
    }

    public String feedbackUrl(HttpServletRequest request, String code) {
        return build(request, "/demo/feedback/" + code);
    }

    public String reportUrl(HttpServletRequest request, String token) {
        return build(request, "/demo/report/" + token);
    }

    private String build(HttpServletRequest request, String path) {
        if (!baseUrl.isEmpty()) {
            return baseUrl + path;
        }
        return ServletUriComponentsBuilder.fromContextPath(request).path(path).build().toUriString();
    }
}
