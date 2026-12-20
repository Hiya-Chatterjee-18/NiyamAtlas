package com.niyamatlas.service;

import com.niyamatlas.dto.UserDto;
import com.niyamatlas.exception.BadRequestException;
import com.niyamatlas.exception.NotFoundException;
import com.niyamatlas.model.Role;
import com.niyamatlas.model.User;
import com.niyamatlas.repository.UserRepository;
import com.niyamatlas.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    public UserDto me(AuthUser viewer) {
        return users.findById(viewer.id()).map(UserDto::from)
                .orElseThrow(() -> new NotFoundException("User not found."));
    }

    /** People an incident can be assigned to. */
    public List<UserDto> agents() {
        return users.findByRoleInOrderByNameAsc(List.of(Role.AGENT, Role.ADMIN)).stream()
                .map(UserDto::from).collect(Collectors.toList());
    }

    public List<UserDto> all() {
        return users.findAllByOrderByNameAsc().stream().map(UserDto::from).collect(Collectors.toList());
    }

    @Transactional
    public UserDto changeRole(AuthUser admin, Long userId, Role role) {
        if (admin.id().equals(userId)) {
            throw new BadRequestException("You can't change your own role. Ask another admin.");
        }
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("User not found."));
        user.setRole(role);
        return UserDto.from(user);
    }
}
