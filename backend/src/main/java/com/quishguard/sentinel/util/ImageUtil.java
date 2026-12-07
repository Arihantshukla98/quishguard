package com.quishguard.sentinel.util;

import org.imgscalr.Scalr;

import java.awt.image.BufferedImage;

/**
 * Image utility for safe dimension checks and resizing.
 * Used for PNG bomb protection and multi-scale preprocessing.
 */
public final class ImageUtil {

    private ImageUtil() {}

    /**
     * Resize image so longest side does not exceed maxDimension pixels.
     * Uses imgscalr 4.2 for high-quality fast resize.
     */
    public static BufferedImage capDimension(BufferedImage img, int maxDimension) {
        int w = img.getWidth();
        int h = img.getHeight();
        if (w <= maxDimension && h <= maxDimension) {
            return img;
        }
        int targetSize = Math.max(w, h) > maxDimension ? maxDimension : Math.max(w, h);
        return Scalr.resize(img, Scalr.Method.QUALITY, Scalr.Mode.FIT_TO_WIDTH, targetSize);
    }

    /**
     * Scale image by factor using imgscalr.
     */
    public static BufferedImage scale(BufferedImage img, double factor) {
        int newW = (int) (img.getWidth() * factor);
        int newH = (int) (img.getHeight() * factor);
        if (newW < 1) newW = 1;
        if (newH < 1) newH = 1;
        return Scalr.resize(img, Scalr.Method.QUALITY, Scalr.Mode.FIT_EXACT, newW, newH);
    }

    /**
     * Rotate image by 90-degree increments.
     */
    public static BufferedImage rotate(BufferedImage img, int degrees) {
        return switch (degrees % 360) {
            case 90  -> Scalr.rotate(img, Scalr.Rotation.CW_90);
            case 180 -> Scalr.rotate(img, Scalr.Rotation.CW_180);
            case 270 -> Scalr.rotate(img, Scalr.Rotation.CW_270);
            default  -> img;  // 0 degrees
        };
    }
}
