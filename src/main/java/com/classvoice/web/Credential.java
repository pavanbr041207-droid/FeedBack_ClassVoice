package com.classvoice.web;

/** One-time display of a temporary password. Passed as a flash attribute, never stored or logged. */
public record Credential(String title, String username, String password) {

    public String getTitle() {
        return title;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }
}
