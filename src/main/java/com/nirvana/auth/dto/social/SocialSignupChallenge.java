package com.nirvana.auth.dto.social;

import java.util.UUID;

public record SocialSignupChallenge(UUID socialSignupToken, String email) {

    @Override
    public String toString() {
        return "SocialSignupChallenge";
    }
}
