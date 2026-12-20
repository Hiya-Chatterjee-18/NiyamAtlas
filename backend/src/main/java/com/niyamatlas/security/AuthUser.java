package com.niyamatlas.security;

import com.niyamatlas.model.Role;

/** The signed-in person, available in controllers through @AuthenticationPrincipal. */
public record AuthUser(Long id, String email, String name, Role role) {
}
