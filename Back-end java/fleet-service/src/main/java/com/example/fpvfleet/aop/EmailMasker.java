package com.example.fpvfleet.aop;

public final class EmailMasker {

    private static final String MASK = "***";

    private EmailMasker() {
    }

    public static String mask(String email) {
        if (email == null) {
            return null;
        }
        int at = email.indexOf('@');
        if (at < 0) {
            return MASK;
        }
        String domain = email.substring(at);
        if (at <= 1) {
            return "*" + domain;
        }
        return email.charAt(0) + MASK + domain;
    }
}
