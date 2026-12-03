package com.nirvana.auth.dto.login;

public record LoginCommand(String email, String password) {

    @Override
    public String toString() {
        return "LoginCommand[email=" + email + "]";
    }
}
