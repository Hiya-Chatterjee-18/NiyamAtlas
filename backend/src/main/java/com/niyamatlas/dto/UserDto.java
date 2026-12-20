package com.niyamatlas.dto;

import com.niyamatlas.model.Role;
import com.niyamatlas.model.User;

public record UserDto(Long id, String name, String email, Role role, String department) {

    public static UserDto from(User u) {
        return u == null ? null : new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getDepartment());
    }
}
