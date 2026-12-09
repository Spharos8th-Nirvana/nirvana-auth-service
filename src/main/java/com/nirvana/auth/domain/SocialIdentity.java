package com.nirvana.auth.domain;

public record SocialIdentity(String subject, String email, boolean emailVerified) {

    @Override
    public String toString() {
        return "SocialIdentity";
    }
}
