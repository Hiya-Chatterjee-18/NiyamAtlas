package com.niyamatlas.service;

import com.niyamatlas.dto.AuthResponse;
import com.niyamatlas.dto.LoginRequest;
import com.niyamatlas.dto.RegisterRequest;
import com.niyamatlas.dto.UserDto;
import com.niyamatlas.exception.BadRequestException;
import com.niyamatlas.exception.TooManyRequestsException;
import com.niyamatlas.exception.UnauthorizedException;
import com.niyamatlas.model.Role;
import com.niyamatlas.model.User;
import com.niyamatlas.repository.UserRepository;
import com.niyamatlas.security.JwtService;
import com.niyamatlas.security.TokenBlacklist;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final TokenBlacklist blacklist;
    private final LoginAttemptService attempts;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       TokenBlacklist blacklist, LoginAttemptService attempts) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.blacklist = blacklist;
        this.attempts = attempts;
    }

    /** The very first account becomes the ADMIN. Everyone after that starts as an EMPLOYEE. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("An account with this email already exists.");
        }
        Role role = users.count() == 0 ? Role.ADMIN : Role.EMPLOYEE;
        String department = req.department() == null || req.department().isBlank() ? null : req.department().trim();
        User user = users.save(new User(req.name().trim(), email, encoder.encode(req.password()), role, department));
        return new AuthResponse(jwt.issue(user), UserDto.from(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (attempts.isBlocked(email)) {
            throw new TooManyRequestsException("Too many failed attempts. Try again in 15 minutes.");
        }
        User user = users.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !encoder.matches(req.password(), user.getPasswordHash())) {
            attempts.recordFailure(email);
            throw new UnauthorizedException("Invalid email or password.");
        }
        attempts.reset(email);
        return new AuthResponse(jwt.issue(user), UserDto.from(user));
    }

    /** Adds the token to the Redis blacklist so it stops working immediately. */
    public void logout(String bearerHeader) {
        if (bearerHeader == null || !bearerHeader.startsWith("Bearer ")) {
            return;
        }
        try {
            Claims claims = jwt.parse(bearerHeader.substring(7));
            blacklist.revoke(claims.getId(), claims.getExpiration().getTime() - System.currentTimeMillis());
        } catch (JwtException | IllegalArgumentException e) {
            // Already invalid or expired: nothing to revoke.
        }
    }
}
