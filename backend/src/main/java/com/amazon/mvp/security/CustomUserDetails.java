package com.amazon.mvp.security;

import com.amazon.mvp.entity.User;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Spring Security UserDetails adapter wrapping the domain User entity.
 */
public class CustomUserDetails implements UserDetails {

    private final User user;

    /**
     * Wraps a domain User entity.
     *
     * @param user domain user
     */
    public CustomUserDetails(User user) {
        this.user = user;
    }

    /**
     * Returns the underlying domain User entity.
     *
     * @return domain user
     */
    public User getUser() {
        return user;
    }

    /**
     * Returns the user's primary key identifier.
     *
     * @return user ID
     */
    public Long getId() {
        return user.getId();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
    }

    @Override
    public String getPassword() {
        return user.getPasswordHash();
    }

    @Override
    public String getUsername() {
        return user.getEmail();
    }

    @Override
    public boolean isEnabled() {
        return user.isEnabled();
    }
}
