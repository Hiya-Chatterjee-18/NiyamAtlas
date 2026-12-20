package com.niyamatlas.controller;

import com.niyamatlas.dto.RoleRequest;
import com.niyamatlas.dto.UserDto;
import com.niyamatlas.security.AuthUser;
import com.niyamatlas.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping("/users/agents")
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public List<UserDto> agents() {
        return service.agents();
    }

    @GetMapping("/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserDto> all() {
        return service.all();
    }

    @PutMapping("/admin/users/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDto changeRole(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                              @Valid @RequestBody RoleRequest request) {
        return service.changeRole(admin, id, request.role());
    }
}
