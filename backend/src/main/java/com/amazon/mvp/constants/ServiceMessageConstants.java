package com.amazon.mvp.constants;

/**
 * Centralized human-readable response messages for service layer operations.
 */
public final class ServiceMessageConstants {

    public static final String SIGNUP_SUCCESS = "User registered successfully";
    public static final String LOGIN_CHALLENGE = "Credentials verified; 2FA verification required";
    public static final String LOGIN_SUCCESS = "Authentication successful";
    public static final String OTP_RESENT = "New 2FA OTP generated";
    public static final String TOKEN_REFRESHED = "Access token refreshed successfully";
    public static final String LOGOUT_SUCCESS = "Logged out successfully";
    public static final String PROFILE_FETCHED = "User profile retrieved";
    public static final String PROFILE_UPDATED = "User profile updated successfully";
    public static final String PASSWORD_RESET_REQUESTED = "If an account exists for that email, a password reset link has been sent";
    public static final String PASSWORD_RESET_SUCCESS = "Password reset successfully";
    public static final String PASSWORD_CHANGED = "Password changed successfully";
    public static final String NOTIFICATIONS_FETCHED = "Notifications retrieved successfully";

    public static final String PRODUCTS_FETCHED = "Products retrieved successfully";
    public static final String PRODUCT_FETCHED = "Product details retrieved";
    public static final String PRODUCT_CREATED = "Product created successfully";
    public static final String PRODUCT_UPDATED = "Product updated successfully";
    public static final String PRODUCT_DELETED = "Product deleted successfully";
    public static final String CATEGORIES_FETCHED = "Categories retrieved successfully";

    public static final String REVIEWS_FETCHED = "Reviews retrieved successfully";
    public static final String REVIEW_CREATED = "Review submitted successfully";
    public static final String REVIEW_UPDATED = "Review updated successfully";
    public static final String REVIEW_DELETED = "Review deleted successfully";

    public static final String CART_FETCHED = "Cart retrieved successfully";
    public static final String CART_ITEM_ADDED = "Item added to cart";
    public static final String CART_MERGED = "Guest cart merged successfully";
    public static final String CART_ITEM_SAVED_FOR_LATER = "Cart item saved for later";
    public static final String CART_ITEM_UPDATED = "Cart item updated";
    public static final String CART_ITEM_REMOVED = "Item removed from cart";
    public static final String CART_CLEARED = "Cart cleared successfully";

    public static final String WISHLIST_FETCHED = "Wishlist retrieved successfully";
    public static final String WISHLIST_ADDED = "Product added to wishlist";
    public static final String WISHLIST_REMOVED = "Product removed from wishlist";
    public static final String WISHLIST_MOVED_TO_CART = "Wishlist item moved to cart";

    public static final String ADDRESSES_FETCHED = "Addresses retrieved successfully";
    public static final String ADDRESS_FETCHED = "Address retrieved successfully";
    public static final String ADDRESS_CREATED = "Address created successfully";
    public static final String ADDRESS_UPDATED = "Address updated successfully";
    public static final String ADDRESS_DELETED = "Address deleted successfully";
    public static final String ADDRESS_DEFAULT_UPDATED = "Default shipping address updated";

    public static final String ORDERS_FETCHED = "Orders retrieved successfully";
    public static final String ORDER_FETCHED = "Order details retrieved";
    public static final String ORDER_CREATED = "Order created successfully";
    public static final String ORDER_CANCELLED = "Order cancelled successfully";
    public static final String ORDER_STATUS_UPDATED = "Order status updated successfully";
    public static final String COD_COLLECTION_RECORDED = "COD collection recorded successfully";
    public static final String COD_COLLECTION_ALREADY_RECORDED = "COD collection was already recorded";

    public static final String PAYMENT_INITIATED = "Payment initiated";
    public static final String PAYMENT_PROCESSED = "Payment confirmation processed";
    public static final String PAYMENT_FETCHED = "Payment status retrieved";
    public static final String PAYMENT_CONFIGURATION_FETCHED = "Payment configuration retrieved";

    public static final String INVOICE_FETCHED = "GST invoice metadata retrieved";

    public static final String ADMIN_DASHBOARD_FETCHED = "Admin dashboard metrics retrieved";
    public static final String ADMIN_USERS_FETCHED = "Users retrieved successfully";
    public static final String ADMIN_USER_UPDATED = "User updated successfully";
    public static final String ADMIN_CATEGORIES_FETCHED = "Admin categories retrieved successfully";
    public static final String CATEGORY_CREATED = "Category created successfully";
    public static final String CATEGORY_UPDATED = "Category updated successfully";
    public static final String CATEGORY_DELETED = "Category archived or deleted successfully";
    public static final String COUPONS_FETCHED = "Coupons retrieved successfully";
    public static final String COUPON_CREATED = "Coupon created successfully";
    public static final String COUPON_UPDATED = "Coupon updated successfully";
    public static final String COUPON_DEACTIVATED = "Coupon deactivated successfully";
    public static final String ORDER_QUOTE_GENERATED = "Order quote calculated successfully";
    public static final String RETURN_CREATED = "Return request submitted successfully";
    public static final String RETURNS_FETCHED = "Return requests retrieved successfully";
    public static final String RETURN_FETCHED = "Return request details retrieved";
    public static final String RETURN_UPDATED = "Return request updated successfully";
    public static final String RETURN_CANCELLED = "Return request cancelled successfully";
    public static final String INVENTORY_ADJUSTED = "Inventory adjustment recorded successfully";
    public static final String INVENTORY_ADJUSTMENTS_FETCHED = "Inventory adjustment history retrieved";
    public static final String ADMIN_REVIEWS_FETCHED = "Reviews retrieved for moderation";
    public static final String REVIEW_MODERATED = "Review moderation updated successfully";
    public static final String SUPPORT_TICKET_CREATED = "Support ticket submitted successfully";
    public static final String SUPPORT_TICKETS_FETCHED = "Support tickets retrieved successfully";
    public static final String SUPPORT_TICKET_FETCHED = "Support ticket details retrieved";
    public static final String SUPPORT_TICKET_REPLIED = "Support ticket reply posted successfully";
    public static final String SUPPORT_TICKET_UPDATED = "Support ticket updated successfully";
    public static final String SUPPORT_TICKET_CLOSED = "Support ticket closed successfully";

    private ServiceMessageConstants() {
    }
}
