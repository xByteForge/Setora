package com.byteforge.setorabackend.review.dtos;

import java.util.Map;

public record ReviewsSummary(int total, float average, Map<Integer, Integer> nrRatingsPerStar) {}
