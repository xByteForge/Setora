package com.byteforge.setorabackend.review.events;

import com.byteforge.setorabackend.review.Review;

/** What the user sees about a review in their history, frozen at the time of the action. */
public record ReviewSnapshot(int reviewId, String businessName, String serviceName, short rating, String content) {

    public static ReviewSnapshot from(Review review) {
        var service = review.getAppointment().getServiceItem();
        return new ReviewSnapshot(
                review.getId(),
                service.getBusiness().getName(),
                service.getName(),
                review.getRating(),
                review.getContent());
    }
}
