package com.krikbuzz.auth;

public record UserPrincipal(String id, String email, String name, Role role) {
    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
