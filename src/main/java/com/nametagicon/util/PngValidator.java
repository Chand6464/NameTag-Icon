package com.nametagicon.util;

import java.util.Set;

/**
 * Validates raw PNG bytes and checks dimensions against supported icon resolutions
 * (16x16, 32x32, 64x64, 128x128, 256x256) without requiring client-only AWT/NativeImage.
 */
public final class PngValidator {
    public static final int MAX_ICON_BYTES = 262_144; // 256 KiB
    public static final Set<Integer> ALLOWED_DIMENSIONS = Set.of(16, 32, 64, 128, 256);

    private static final byte[] PNG_SIGNATURE = new byte[]{
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private PngValidator() {
    }

    public record ValidationResult(boolean valid, int width, int height, String errorMessage) {
        public static ValidationResult ok(int width, int height) {
            return new ValidationResult(true, width, height, null);
        }

        public static ValidationResult fail(String message) {
            return new ValidationResult(false, 0, 0, message);
        }
    }

    public static ValidationResult validate(byte[] data) {
        if (data == null || data.length < 24) {
            return ValidationResult.fail("File is empty or too small to be a valid PNG.");
        }
        if (data.length > MAX_ICON_BYTES) {
            return ValidationResult.fail("PNG file exceeds the 256 KiB maximum size limit.");
        }

        for (int i = 0; i < PNG_SIGNATURE.length; i++) {
            if (data[i] != PNG_SIGNATURE[i]) {
                return ValidationResult.fail("File is not a valid PNG image.");
            }
        }

        // First chunk after the 8-byte signature must be IHDR (length 13 at bytes 8..11, type "IHDR" at bytes 12..15)
        if (data[12] != 'I' || data[13] != 'H' || data[14] != 'D' || data[15] != 'R') {
            return ValidationResult.fail("PNG is missing a valid IHDR header.");
        }

        int width = readBigEndianInt(data, 16);
        int height = readBigEndianInt(data, 20);

        if (width <= 0 || height <= 0) {
            return ValidationResult.fail("PNG has invalid dimensions.");
        }
        if (width != height || !ALLOWED_DIMENSIONS.contains(width)) {
            return ValidationResult.fail(
                "Unsupported size " + width + "x" + height + ". Allowed: 16x16, 32x32, 64x64, 128x128, or 256x256."
            );
        }

        return ValidationResult.ok(width, height);
    }

    private static int readBigEndianInt(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24)
            | ((data[offset + 1] & 0xFF) << 16)
            | ((data[offset + 2] & 0xFF) << 8)
            | (data[offset + 3] & 0xFF);
    }
}
