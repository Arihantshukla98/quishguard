package com.quishguard.sentinel.pipeline;

import com.quishguard.sentinel.util.ImageUtil;
import org.springframework.stereotype.Service;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Pure-Java image preprocessor implementing grayscale conversion,
 * adaptive Gaussian thresholding, and CLAHE across multiple scales and rotations.
 */
@Service
public class ImagePreprocessor {

    private static final int MAX_DIMENSION_BEFORE_SCALE = 1400;
    private static final double[] LARGE_IMAGE_SCALES = {0.75, 1.0};
    private static final double[] SMALL_IMAGE_SCALES = {1.0, 1.5, 2.0};
    private static final int[] ROTATIONS = {0, 90, 180, 270};
    private static final int ADAPTIVE_BLOCK_SIZE = 11;
    private static final double ADAPTIVE_C = 2.0;
    private static final double CLAHE_CLIP_LIMIT = 2.0;
    private static final int CLAHE_GRID_SIZE = 8;

    /**
     * Preprocess image into multi-scale, multi-rotation thresholded and CLAHE variants.
     *
     * @param original source image
     * @return list of preprocessed variants (thresholded + CLAHE across scales and rotations)
     */
    public List<BufferedImage> preprocess(BufferedImage original) {
        List<BufferedImage> variants = new ArrayList<>();
        preprocessAndConsume(original, variants::add, () -> false);
        return variants;
    }

    /**
     * Stream preprocessed variants one at a time, starting with fast upright passes and
     * skipping heavy rotations/scales once QR codes have already been detected.
     */
    public void preprocessAndConsume(BufferedImage original,
                                     Consumer<BufferedImage> consumer,
                                     BooleanSupplier foundAnyQr) {
        BufferedImage capped = ImageUtil.capDimension(original, MAX_DIMENSION_BEFORE_SCALE);
        consumer.accept(capped);

        int maxDim = Math.max(capped.getWidth(), capped.getHeight());
        int[] baseGray = toGrayscale(capped, capped.getWidth(), capped.getHeight());
        BufferedImage baseClahe = toGrayImage(
            applyClahe(baseGray, capped.getWidth(), capped.getHeight(),
                CLAHE_CLIP_LIMIT, CLAHE_GRID_SIZE, CLAHE_GRID_SIZE),
            capped.getWidth(), capped.getHeight()
        );
        consumer.accept(baseClahe);

        if (foundAnyQr.getAsBoolean()) {
            return;
        }

        // Fallback sweep for rotated, faint, or small QR codes
        BufferedImage baseThreshold = toGrayImage(
            adaptiveThresholdGaussian(baseGray, capped.getWidth(), capped.getHeight(),
                ADAPTIVE_BLOCK_SIZE, ADAPTIVE_C),
            capped.getWidth(), capped.getHeight()
        );
        baseGray = null;

        for (int rot : ROTATIONS) {
            consumer.accept(rot == 0 ? baseThreshold : ImageUtil.rotate(baseThreshold, rot));
            if (foundAnyQr.getAsBoolean()) return;
            if (rot != 0) {
                consumer.accept(ImageUtil.rotate(baseClahe, rot));
                if (foundAnyQr.getAsBoolean()) return;
            }
        }
        baseThreshold = null;
        baseClahe = null;

        double[] scales = maxDim > 1000 ? LARGE_IMAGE_SCALES : SMALL_IMAGE_SCALES;
        for (double scale : scales) {
            if (scale == 1.0) continue;
            BufferedImage scaled = ImageUtil.scale(capped, scale);
            int w = scaled.getWidth();
            int h = scaled.getHeight();
            int[] gray = toGrayscale(scaled, w, h);
            scaled = null;

            BufferedImage thresholdedImg = toGrayImage(
                adaptiveThresholdGaussian(gray, w, h, ADAPTIVE_BLOCK_SIZE, ADAPTIVE_C), w, h
            );
            for (int rot : ROTATIONS) {
                consumer.accept(rot == 0 ? thresholdedImg : ImageUtil.rotate(thresholdedImg, rot));
                if (foundAnyQr.getAsBoolean()) return;
            }
            thresholdedImg = null;

            BufferedImage claheImg = toGrayImage(
                applyClahe(gray, w, h, CLAHE_CLIP_LIMIT, CLAHE_GRID_SIZE, CLAHE_GRID_SIZE), w, h
            );
            gray = null;
            for (int rot : ROTATIONS) {
                consumer.accept(rot == 0 ? claheImg : ImageUtil.rotate(claheImg, rot));
                if (foundAnyQr.getAsBoolean()) return;
            }
        }
    }

    private int[] toGrayscale(BufferedImage img, int w, int h) {
        int[] row = new int[w];
        int[] gray = new int[w * h];
        for (int y = 0; y < h; y++) {
            img.getRGB(0, y, w, 1, row, 0, w);
            int offset = y * w;
            for (int x = 0; x < w; x++) {
                int p = row[x];
                int r = (p >> 16) & 0xFF;
                int g = (p >> 8) & 0xFF;
                int b = p & 0xFF;
                gray[offset + x] = (r * 77 + g * 150 + b * 29) >> 8;
            }
        }
        return gray;
    }

    private BufferedImage toGrayImage(int[] gray, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        byte[] dst = ((DataBufferByte) out.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < gray.length; i++) {
            dst[i] = (byte) gray[i];
        }
        return out;
    }

    /**
     * Separable Gaussian adaptive binary thresholding matching OpenCV's ADAPTIVE_THRESH_GAUSSIAN_C.
     */
    private int[] adaptiveThresholdGaussian(int[] gray, int w, int h, int blockSize, double c) {
        int radius = blockSize / 2;
        double sigma = 0.3 * ((blockSize - 1) * 0.5 - 1.0) + 0.8;
        float[] kernel = buildGaussianKernel(radius, sigma);

        float[] horiz = new float[w * h];
        for (int y = 0; y < h; y++) {
            int rowOffset = y * w;
            for (int x = 0; x < w; x++) {
                float sum = 0.0f;
                for (int k = -radius; k <= radius; k++) {
                    int sx = clamp(x + k, 0, w - 1);
                    sum += gray[rowOffset + sx] * kernel[k + radius];
                }
                horiz[rowOffset + x] = sum;
            }
        }

        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            int rowOffset = y * w;
            for (int x = 0; x < w; x++) {
                float mean = 0.0f;
                for (int k = -radius; k <= radius; k++) {
                    int sy = clamp(y + k, 0, h - 1);
                    mean += horiz[sy * w + x] * kernel[k + radius];
                }
                out[rowOffset + x] = gray[rowOffset + x] > (mean - c) ? 255 : 0;
            }
        }
        return out;
    }

    private float[] buildGaussianKernel(int radius, double sigma) {
        float[] kernel = new float[radius * 2 + 1];
        double twoSigmaSq = 2.0 * sigma * sigma;
        double sum = 0.0;
        for (int i = -radius; i <= radius; i++) {
            double val = Math.exp(-(i * i) / twoSigmaSq);
            kernel[i + radius] = (float) val;
            sum += val;
        }
        for (int i = 0; i < kernel.length; i++) {
            kernel[i] /= (float) sum;
        }
        return kernel;
    }

    /**
     * Contrast Limited Adaptive Histogram Equalization (CLAHE) with bilinear tile interpolation.
     */
    private int[] applyClahe(int[] gray, int w, int h, double clipLimit, int gridX, int gridY) {
        int tx = Math.max(1, Math.min(gridX, w));
        int ty = Math.max(1, Math.min(gridY, h));
        int[][][] luts = new int[ty][tx][256];

        for (int iy = 0; iy < ty; iy++) {
            int y0 = (iy * h) / ty;
            int y1 = ((iy + 1) * h) / ty;
            for (int ix = 0; ix < tx; ix++) {
                int x0 = (ix * w) / tx;
                int x1 = ((ix + 1) * w) / tx;
                luts[iy][ix] = buildClippedLut(gray, w, x0, y0, x1, y1, clipLimit);
            }
        }

        int[] out = new int[w * h];
        double tileW = (double) w / tx;
        double tileH = (double) h / ty;

        for (int y = 0; y < h; y++) {
            double gy = (y + 0.5) / tileH - 0.5;
            int iy0 = clamp((int) Math.floor(gy), 0, ty - 1);
            int iy1 = clamp(iy0 + 1, 0, ty - 1);
            double wy = iy0 == iy1 ? 0.0 : clampDouble(gy - iy0, 0.0, 1.0);

            int rowOffset = y * w;
            for (int x = 0; x < w; x++) {
                double gx = (x + 0.5) / tileW - 0.5;
                int ix0 = clamp((int) Math.floor(gx), 0, tx - 1);
                int ix1 = clamp(ix0 + 1, 0, tx - 1);
                double wx = ix0 == ix1 ? 0.0 : clampDouble(gx - ix0, 0.0, 1.0);

                int v = gray[rowOffset + x];
                double top = luts[iy0][ix0][v] * (1.0 - wx) + luts[iy0][ix1][v] * wx;
                double bot = luts[iy1][ix0][v] * (1.0 - wx) + luts[iy1][ix1][v] * wx;
                out[rowOffset + x] = clamp((int) Math.round(top * (1.0 - wy) + bot * wy), 0, 255);
            }
        }
        return out;
    }

    private int[] buildClippedLut(int[] gray, int stride, int x0, int y0, int x1, int y1, double clipLimit) {
        int[] hist = new int[256];
        int count = 0;
        for (int y = y0; y < y1; y++) {
            int rowOffset = y * stride;
            for (int x = x0; x < x1; x++) {
                hist[gray[rowOffset + x]]++;
                count++;
            }
        }

        int limit = Math.max(1, (int) Math.round(clipLimit * count / 256.0));
        int excess = 0;
        for (int i = 0; i < 256; i++) {
            if (hist[i] > limit) {
                excess += hist[i] - limit;
                hist[i] = limit;
            }
        }

        int avgInc = excess / 256;
        int rem = excess % 256;
        for (int i = 0; i < 256; i++) {
            hist[i] += avgInc + (i < rem ? 1 : 0);
        }

        int[] lut = new int[256];
        int cdf = 0;
        int scaleDenom = Math.max(1, count);
        for (int i = 0; i < 256; i++) {
            cdf += hist[i];
            lut[i] = clamp((int) Math.round(cdf * 255.0 / scaleDenom), 0, 255);
        }
        return lut;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double clampDouble(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}
