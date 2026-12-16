package com.byteforge.setorabackend.business.events;

import com.byteforge.setorabackend.business.model.Business;

/** What the user sees about a business in their history, frozen at the time of the action. */
public record BusinessSnapshot(int businessId, String name, String slug) {

    public static BusinessSnapshot from(Business business) {
        return new BusinessSnapshot(business.getId(), business.getName(), business.getSlug());
    }
}
