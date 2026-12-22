package com.krikbuzz.web;

import com.krikbuzz.core.Tokens;
import com.krikbuzz.data.Store;
import com.krikbuzz.data.User;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

@Component
public class Auth {
    private final Store store;
    private final Tokens tokens;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
    private final String adminEmail, adminPassword;

    public Auth(Store store, @Value("${app.token-secret}") String secret,
                @Value("${app.admin-email}") String adminEmail,
                @Value("${app.admin-password}") String adminPassword) {
        this.store = store;
        // With no TOKEN_SECRET, logins are forgotten on restart. Set it in production.
        this.tokens = new Tokens(secret.isBlank() ? UUID.randomUUID().toString() : secret);
        this.adminEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        this.adminPassword = adminPassword;
    }

    /** The only way to get an admin: environment variables on the server. */
    @PostConstruct
    void seedAdmin() {
        if (adminEmail.isBlank() || adminPassword.length() < 8) return;
        if (store.userByEmail(adminEmail).isEmpty()) {
            store.createUser(adminEmail, "Admin", bcrypt.encode(adminPassword), "admin");
        } else {
            store.makeAdmin(adminEmail, bcrypt.encode(adminPassword));
        }
    }

    public String hash(String password) { return bcrypt.encode(password); }

    public boolean matches(String password, String hash) { return bcrypt.matches(password, hash); }

    public String token(User user) {
        return tokens.create(user.id(), System.currentTimeMillis() + Duration.ofDays(7).toMillis());
    }

    /** The role is read from the database on every request, never from the client. */
    public User require(String header) {
        if (header != null && header.startsWith("Bearer ")) {
            var id = tokens.verify(header.substring(7), System.currentTimeMillis());
            if (id.isPresent()) {
                var user = store.userById(id.getAsLong());
                if (user.isPresent()) return user.get();
            }
        }
        throw new ApiError(HttpStatus.UNAUTHORIZED, "Please log in");
    }
}
