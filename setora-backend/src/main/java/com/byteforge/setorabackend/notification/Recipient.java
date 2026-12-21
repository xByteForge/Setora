package com.byteforge.setorabackend.notification;

import com.byteforge.setorabackend.user.User;

/**
 * Someone to notify about an action.
 *
 * @param userId null for a guest client (no account), who is reached only by email/phone
 * @param client true for the appointment's client, false for staff or other users
 */
public record Recipient(Integer userId, String email, String phone, boolean client) {

    public static Recipient of(User user, boolean client) {
        return new Recipient(user.getId(), user.getEmail(), user.getPhoneNumber(), client);
    }
}
