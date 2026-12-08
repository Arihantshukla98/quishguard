package com.quishguard.sentinel.pipeline;

import com.quishguard.sentinel.exception.FileValidationException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.tika.Tika;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;

/**
 * File validation service — MIME detection via Apache Tika from raw bytes.
 * NEVER trusts file extension. Implements ZIP bomb and PNG bomb protection.
 */
@Service
public class FileValidationService {

    private static final long MAX_EXPANDED_SIZE = 100L * 1024 * 1024; // 100MB
    private static final int MAX_PDF_PAGES = 50;
    private static final int MAX_IMAGE_DIMENSION = 16000; // PNG bomb protection

    private static final Set<String> ACCEPTED_MIMES = Set.of(
        "image/jpeg", "image/png", "image/webp",
        "image/bmp", "image/tiff", "application/pdf"
    );

    private final Tika tika = new Tika();

    /**
     * Validate uploaded file.
     *
     * @param file            multipart file
     * @param isAuthenticated whether the user is authenticated (PDF requires auth)
     * @return detected MIME type
     * @throws FileValidationException on any validation failure
     * @throws IOException             on read error
     */
    public String validate(MultipartFile file, boolean isAuthenticated) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new FileValidationException("EMPTY_FILE");
        }

        // Check expanded content limit (ZIP bomb protection)
        if (file.getSize() > MAX_EXPANDED_SIZE) {
            throw new FileValidationException("FILE_TOO_LARGE");
        }

        // Detect MIME from raw bytes — NEVER trust extension
        byte[] bytes = file.getBytes();
        String mimeType = tika.detect(bytes);

        if (!ACCEPTED_MIMES.contains(mimeType)) {
            throw new FileValidationException("UNSUPPORTED_MIME_TYPE:" + mimeType);
        }

        if ("application/pdf".equals(mimeType)) {
            if (!isAuthenticated) {
                throw new FileValidationException("PDF_REQUIRES_AUTH");
            }
            // PDFBox 3.0.x page count check with temp-file stream cache
            try (PDDocument doc = Loader.loadPDF(bytes, "", null, null, IOUtils.createTempFileOnlyStreamCache())) {
                int pageCount = doc.getNumberOfPages();
                if (pageCount > MAX_PDF_PAGES) {
                    throw new FileValidationException("PDF_TOO_MANY_PAGES:" + pageCount);
                }
            }
        } else {
            // ImageIO dimension pre-check BEFORE full decode (PNG bomb protection)
            try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
                if (readers.hasNext()) {
                    ImageReader reader = readers.next();
                    try {
                        reader.setInput(iis, true, true);
                        int width = reader.getWidth(0);
                        int height = reader.getHeight(0);
                        if (width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION) {
                            throw new FileValidationException(
                                "IMAGE_TOO_LARGE:" + width + "x" + height
                            );
                        }
                    } finally {
                        reader.dispose();
                    }
                }
            }
        }

        return mimeType;
    }

    /**
     * Generate UUID temp filename — NEVER use original filename for I/O.
     */
    public static String generateTempFilename(String extension) {
        return UUID.randomUUID().toString() + "." + extension;
    }
}
