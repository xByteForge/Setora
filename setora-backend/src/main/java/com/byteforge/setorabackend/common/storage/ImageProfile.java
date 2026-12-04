package com.byteforge.setorabackend.common.storage;

public record ImageProfile(
        long maxBytes,
        long maxPixels,
        int maxDimension,
        String outputFormat,
        String contentType,
        String extension,
        float jpegQuality) {

    public static final ImageProfile AVATAR =
            new ImageProfile(2L * 1024 * 1024, 4_000_000, 512, "png", "image/png", ".png", 1.0f);

    public static final ImageProfile BUSINESS_PHOTO =
            new ImageProfile(8L * 1024 * 1024, 20_000_000, 1600, "jpeg", "image/jpeg", ".jpg", 0.85f);
}
