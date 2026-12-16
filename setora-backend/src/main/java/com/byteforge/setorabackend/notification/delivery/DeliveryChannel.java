package com.byteforge.setorabackend.notification.delivery;

/**
 * Extra ways of delivering a notification, on top of the saved (in-app) one.
 * Stored by name: do not rename existing constants.
 */
public enum DeliveryChannel {
    EMAIL(true),
    SMS(false);

    // used when the user has not saved a preference for this channel
    private final boolean enabledByDefault;

    DeliveryChannel(boolean enabledByDefault) {
        this.enabledByDefault = enabledByDefault;
    }

    public boolean isEnabledByDefault() {
        return enabledByDefault;
    }
}
