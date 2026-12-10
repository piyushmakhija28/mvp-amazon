package com.amazon.mvp.security;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Utility methods for extracting the authenticated user from Spring SecurityContext.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * Returns the currently authenticated domain User entity.
     *
     * @return authenticated User
     * @throws UnauthorizedException when no authenticated user is present
     */
    public static User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails details)) {
            throw new UnauthorizedException("Authentication required");
        }
        return details.getUser();
    }
}
