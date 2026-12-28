package com.msoa.auth;

import io.jsonwebtoken.JwtException;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final JwtService jwt;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Set<String> revoked = ConcurrentHashMap.newKeySet();

    public AuthController(UserRepository users, JwtService jwt) {
        this.users = users;
        this.jwt = jwt;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest req) {
        if (users.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered.");
        }
        User user = new User(req.name(), req.email(), encoder.encode(req.password()));
        return UserResponse.from(users.save(user));
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        User user = users.findByEmail(req.email())
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid email or password."));
        return new LoginResponse(UserResponse.from(user), jwt.generate(user));
    }

    @GetMapping("/me")
    public UserResponse me(@RequestHeader(value = "Authorization", required = false) String header) {
        return UserResponse.from(currentUser(header));
    }

    @PostMapping("/logout")
    public Map<String, Boolean> logout(@RequestHeader(value = "Authorization", required = false) String header) {
        currentUser(header);
        revoked.add(header.substring(7));
        return Map.of("success", true);
    }

    private User currentUser(String header) {
        ResponseStatusException unauthorized = new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Invalid or missing token.");
        if (header == null || !header.startsWith("Bearer ")) throw unauthorized;
        String token = header.substring(7);
        if (revoked.contains(token)) throw unauthorized;
        try {
            return users.findById(jwt.userId(token)).orElseThrow(() -> unauthorized);
        } catch (JwtException | IllegalArgumentException e) {
            throw unauthorized;
        }
    }
}