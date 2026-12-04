package com.classvoice.domain;

/** MAIN admins can do everything; LIMITED admins are created by a main admin and have fewer permissions. */
public final class AdminLevel {
    public static final String MAIN = "MAIN";
    public static final String LIMITED = "LIMITED";

    private AdminLevel() {
    }
}
