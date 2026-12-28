package com.msoa.auth;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository users;

    public DataSeeder(UserRepository users) {
        this.users = users;
    }

    @Override
    public void run(String... args) {
        if (!users.existsByEmail("demo@msoa.shop")) {
            users.save(new User("Demo Customer", "demo@msoa.shop",
                    new BCryptPasswordEncoder().encode("demo123")));
        }
    }
}