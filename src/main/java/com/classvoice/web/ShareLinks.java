package com.classvoice.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Builds the permanent public URL of a session. Set classvoice.public-base-url to fix it behind a proxy. */
@Component
public class ShareLinks {

    private final String baseUrl;

    public ShareLinks(@Value("${classvoice.public-base-url:}") String baseUrl) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
    }

    public String url(HttpServletRequest request, String code) {
        if (!baseUrl.isEmpty()) {
            return baseUrl + "/s/" + code;
        }
        return ServletUriComponentsBuilder.fromContextPath(request).path("/s/{code}").buildAndExpand(code).toUriString();
    }
}
