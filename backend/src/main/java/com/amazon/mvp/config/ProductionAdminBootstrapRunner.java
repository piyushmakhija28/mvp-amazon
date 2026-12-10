package com.amazon.mvp.config;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.repository.UserRepository;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates one initial administrator only when production has no enabled administrator account. */
@Component
@Profile("prod")
public class ProductionAdminBootstrapRunner implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String fullName;

    public ProductionAdminBootstrapRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap-admin.email:}") String email,
            @Value("${app.bootstrap-admin.password:}") String password,
            @Value("${app.bootstrap-admin.full-name:Store Administrator}") String fullName) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.countByRoleAndEnabled(Role.ADMIN, true) > 0) {
            return;
        }
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.isBlank() || password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "No enabled administrator exists; configure BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD");
        }
        if (normalizedEmail.equals("admin@amazonmvp.com") || normalizedEmail.equals("buyer@amazonmvp.com")) {
            throw new IllegalStateException("Production bootstrap must use a unique, non-demo administrator email");
        }
        if (normalizedEmail.length() > 150 || !isValidEmail(normalizedEmail)) {
            throw new IllegalStateException("Production bootstrap administrator email is invalid");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalStateException("Production bootstrap email is already assigned to another account");
        }
        if (fullName != null && fullName.trim().length() > 100) {
            throw new IllegalStateException("Bootstrap administrator name cannot exceed 100 characters");
        }
        requireStrongPassword(password);
        userRepository.save(User.builder()
                .fullName(fullName == null || fullName.isBlank() ? "Store Administrator" : fullName.trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(password))
                .role(Role.ADMIN)
                .twoFactorEnabled(true)
                .enabled(true)
                .build());
    }

    private void requireStrongPassword(String candidate) {
        boolean hasLower = candidate.chars().anyMatch(Character::isLowerCase);
        boolean hasUpper = candidate.chars().anyMatch(Character::isUpperCase);
        boolean hasDigit = candidate.chars().anyMatch(Character::isDigit);
        boolean hasSymbol = candidate.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));
        if (candidate.length() < 16 || candidate.getBytes(StandardCharsets.UTF_8).length > 72
                || !hasLower || !hasUpper || !hasDigit || !hasSymbol) {
            throw new IllegalStateException(
                    "Bootstrap admin password must be at least 16 characters, use mixed character classes, and fit BCrypt's 72-byte limit");
        }
    }

    private boolean isValidEmail(String candidate) {
        try {
            InternetAddress address = new InternetAddress(candidate, true);
            address.validate();
            return address.getAddress().equals(candidate);
        } catch (AddressException exception) {
            return false;
        }
    }
}
