package com.amazon.mvp.enums;

/**
 * Platform user authorization roles.
 */
public enum Role {

    /**
     * Standard storefront customer role.
     */
    CUSTOMER("Customer"),

    /**
     * Store administrator role with catalog and order fulfillment privileges.
     */
    ADMIN("Administrator");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the human-readable display name for this role.
     *
     * @return display name
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Indicates whether this role grants administrative privileges.
     *
     * @return true when ADMIN
     */
    public boolean isAdmin() {
        return this == ADMIN;
    }
}
