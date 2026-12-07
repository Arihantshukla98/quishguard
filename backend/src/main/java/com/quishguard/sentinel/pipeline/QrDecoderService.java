package com.quishguard.sentinel.pipeline;

import com.google.zxing.*;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.multi.GenericMultipleBarcodeReader;
import org.springframework.stereotype.Service;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

/**
 * QR decoder using ZXing GenericMultipleBarcodeReader 3.5.3 — as specified in paper.
 * Returns detected QR codes with EXACT ResultPoint bounding boxes for overlay positioning.
 * NEVER throws if no QR found — returns empty list.
 */
@Service
public class QrDecoderService {

    /**
     * Detected QR code with decoded URL and pixel-precise bounding box.
     *
     * @param decodedUrl    the decoded URL string
     * @param resultPoints  ZXing ResultPoints (finder patterns)
     * @param boundingBox   pixel rectangle: min/max of ResultPoints + 15px margin
     */
    public record DetectedQrCode(
            String decodedUrl,
            ResultPoint[] resultPoints,
            Rectangle boundingBox
    ) {}

    /**
     * Decode all QR codes in the given image.
     * Only returns HTTP/HTTPS URLs — filters out other QR data.
     * Deduplicates by URL — same URL at multiple scales = counted once.
     *
     * @param image source image to scan
     * @return list of detected QR codes (may be empty, NEVER null)
     */
    public List<DetectedQrCode> decodeAll(BufferedImage image) {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.ALSO_INVERTED, Boolean.TRUE);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE));

        List<DetectedQrCode> results = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();

        try {
            LuminanceSource source = new BufferedImageLuminanceSource(image);
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));

            // ZXing GenericMultipleBarcodeReader — detects multiple QR codes per image
            MultiFormatReader formatReader = new MultiFormatReader();
            GenericMultipleBarcodeReader reader = new GenericMultipleBarcodeReader(formatReader);

            Result[] decoded = reader.decodeMultiple(bitmap, hints);

            if (decoded == null) return results;

            for (Result result : decoded) {
                String text = result.getText();
                if (text == null) continue;

                // Filter: only http:// or https:// URLs
                if (!text.startsWith("http://") && !text.startsWith("https://")) continue;

                // Deduplicate
                if (seenUrls.contains(text)) continue;
                seenUrls.add(text);

                ResultPoint[] points = result.getResultPoints();
                Rectangle bbox = computeBoundingBox(points, image.getWidth(), image.getHeight());

                results.add(new DetectedQrCode(text, points, bbox));
            }

        } catch (NotFoundException e) {
            // No QR found — return empty list (NEVER throw)
        } catch (Exception e) {
            // Any other error — return empty list (NEVER throw)
        }

        return results;
    }

    /**
     * Compute bounding box from ZXing ResultPoint[] with 15px margin.
     * Overlay is EXACTLY sized to QR code — not a fixed box.
     *
     * minX = min of all resultPoints[i].getX()
     * maxX = max of all resultPoints[i].getX()
     * minY = min of all resultPoints[i].getY()
     * maxY = max of all resultPoints[i].getY()
     * overlay = Rectangle(minX-15, minY-15, (maxX-minX)+30, (maxY-minY)+30)
     */
    private Rectangle computeBoundingBox(ResultPoint[] points, int imgWidth, int imgHeight) {
        if (points == null || points.length == 0) {
            return new Rectangle(0, 0, imgWidth, imgHeight);
        }

        float minX = Float.MAX_VALUE, maxX = Float.MIN_VALUE;
        float minY = Float.MAX_VALUE, maxY = Float.MIN_VALUE;

        for (ResultPoint p : points) {
            if (p == null) continue;
            minX = Math.min(minX, p.getX());
            maxX = Math.max(maxX, p.getX());
            minY = Math.min(minY, p.getY());
            maxY = Math.max(maxY, p.getY());
        }

        int x = Math.max(0, (int) minX - 15);
        int y = Math.max(0, (int) minY - 15);
        int w = (int) (maxX - minX) + 30;
        int h = (int) (maxY - minY) + 30;

        // Clamp to image bounds
        if (x + w > imgWidth) w = imgWidth - x;
        if (y + h > imgHeight) h = imgHeight - y;

        return new Rectangle(x, y, w, h);
    }
}
