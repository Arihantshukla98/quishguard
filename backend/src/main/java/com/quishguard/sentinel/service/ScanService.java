package com.quishguard.sentinel.service;

import com.quishguard.sentinel.analysis.UrlAnalysisOrchestrator;
import com.quishguard.sentinel.dto.QrResultDto;
import com.quishguard.sentinel.dto.ScanResultDto;
import com.quishguard.sentinel.entity.QrResultEntity;
import com.quishguard.sentinel.entity.ScanSessionEntity;
import com.quishguard.sentinel.exception.FileValidationException;
import com.quishguard.sentinel.pipeline.FileValidationService;
import com.quishguard.sentinel.pipeline.ImagePreprocessor;
import com.quishguard.sentinel.pipeline.QrDecoderService;
import com.quishguard.sentinel.repository.QrResultRepository;
import com.quishguard.sentinel.repository.ScanSessionRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Scan service — full pipeline orchestration.
 * PDF: PDFBox 3.0.x, page-by-page at 300 DPI.
 * Image: ImagePreprocessor 16 variants → QrDecoderService → UrlAnalysisOrchestrator.
 */
@Service
public class ScanService {

    private static final Logger log = LoggerFactory.getLogger(ScanService.class);

    private final FileValidationService fileValidation;
    private final ImagePreprocessor imagePreprocessor;
    private final QrDecoderService qrDecoder;
    private final UrlAnalysisOrchestrator orchestrator;
    private final ScanSessionRepository sessionRepository;
    private final QrResultRepository qrResultRepository;
    private final AuditLogService auditLogService;

    public ScanService(FileValidationService fileValidation,
                       ImagePreprocessor imagePreprocessor,
                       QrDecoderService qrDecoder,
                       UrlAnalysisOrchestrator orchestrator,
                       ScanSessionRepository sessionRepository,
                       QrResultRepository qrResultRepository,
                       AuditLogService auditLogService) {
        this.fileValidation = fileValidation;
        this.imagePreprocessor = imagePreprocessor;
        this.qrDecoder = qrDecoder;
        this.orchestrator = orchestrator;
        this.sessionRepository = sessionRepository;
        this.qrResultRepository = qrResultRepository;
        this.auditLogService = auditLogService;
    }

    public ScanResultDto processScan(MultipartFile file, String originalFilename,
                                     boolean isAuthenticated, String userId) throws IOException {
        // 1. Validate file
        String mimeType = fileValidation.validate(file, isAuthenticated);

        // 2. Generate UUID session
        UUID sessionId = UUID.randomUUID();
        long startTime = System.currentTimeMillis();

        auditLogService.log("SCAN_STARTED", "session=" + sessionId);

        List<QrResultEntity> allQrResults = new ArrayList<>();
        int pagesScanned = 1;
        byte[] bytes = file.getBytes();

        if ("application/pdf".equals(mimeType)) {
            pagesScanned = processPdf(bytes, sessionId, allQrResults);
        } else {
            processImage(bytes, sessionId, 1, allQrResults);
        }

        // 6. Overall verdict
        String overallVerdict = computeOverallVerdict(allQrResults);
        long latencyMs = System.currentTimeMillis() - startTime;

        // 7. Save session
        ScanSessionEntity session = ScanSessionEntity.builder()
            .id(sessionId)
            .userId(userId != null ? UUID.fromString(userId) : null)
            .filenameOriginal(originalFilename)
            .fileType(mimeType)
            .pagesScanned(pagesScanned)
            .qrCount(allQrResults.size())
            .overallVerdict(overallVerdict)
            .latencyMs(latencyMs)
            .scanDurationMs(latencyMs)
            .source("WEB")
            .createdAt(LocalDateTime.now())
            .build();
        sessionRepository.save(session);

        // Save all QR results
        qrResultRepository.saveAll(allQrResults);
        auditLogService.log("SCAN_COMPLETED",
            "session=" + sessionId + " qrCount=" + allQrResults.size() + " verdict=" + overallVerdict);

        // Build response
        List<QrResultDto> qrDtos = allQrResults.stream()
            .map(this::toDto)
            .collect(Collectors.toList());

        return new ScanResultDto(
            sessionId.toString(), originalFilename, mimeType,
            pagesScanned, allQrResults.size(), overallVerdict,
            latencyMs, qrDtos, LocalDateTime.now().toString()
        );
    }

    private int processPdf(byte[] bytes, UUID sessionId, List<QrResultEntity> results) {
        // PDFBox 3.0.x — temp-file stream cache avoids keeping large PDF streams on heap
        try (PDDocument doc = Loader.loadPDF(bytes, "", null, null, IOUtils.createTempFileOnlyStreamCache())) {
            // DISABLE JavaScript for security
            doc.getDocumentCatalog().setOpenAction(null);

            PDFRenderer renderer = new PDFRenderer(doc);
            int pageCount = Math.min(doc.getNumberOfPages(), 50);

            for (int pageIdx = 0; pageIdx < pageCount; pageIdx++) {
                // Cap rendered page longest side to 1400px regardless of PDF MediaBox/CropBox size
                var box = doc.getPage(pageIdx).getCropBox();
                float maxPt = box != null ? Math.max(box.getWidth(), box.getHeight()) : 0f;
                float scale = maxPt > 0f ? Math.min(180f / 72f, 1400f / maxPt) : (180f / 72f);

                BufferedImage pageImage = renderer.renderImage(pageIdx, scale);
                processImage(null, sessionId, pageIdx + 1, results, pageImage);
                pageImage = null;
            }

            return pageCount;
        } catch (Exception e) {
            log.error("PDF processing failed: {}", e.getMessage(), e);
            return 0;
        }
    }

    private void processImage(byte[] bytes, UUID sessionId, int pageNumber,
                               List<QrResultEntity> results) throws IOException {
        BufferedImage image = bytes != null
            ? ImageIO.read(new ByteArrayInputStream(bytes))
            : null;
        if (image == null) return;
        processImage(bytes, sessionId, pageNumber, results, image);
    }

    private void processImage(byte[] bytes, UUID sessionId, int pageNumber,
                               List<QrResultEntity> results, BufferedImage image) {
        // Stream variants one-by-one and deduplicate by URL to avoid holding all variants in memory
        Set<String> seenUrls = new HashSet<>();
        List<QrDecoderService.DetectedQrCode> allDetected = new ArrayList<>();

        imagePreprocessor.preprocessAndConsume(image, variant -> {
            List<QrDecoderService.DetectedQrCode> detected = qrDecoder.decodeAll(variant);
            for (QrDecoderService.DetectedQrCode qr : detected) {
                if (seenUrls.add(qr.decodedUrl())) {
                    allDetected.add(qr);
                }
            }
        }, () -> !allDetected.isEmpty());

        // Analyze each unique URL
        for (QrDecoderService.DetectedQrCode qr : allDetected) {
            UrlAnalysisOrchestrator.AnalysisResult analysis = orchestrator.analyze(qr.decodedUrl());

            QrResultEntity entity = QrResultEntity.builder()
                .sessionId(sessionId)
                .pageNumber(pageNumber)
                .decodedUrl(qr.decodedUrl())
                .threatScore(analysis.finalScore())
                .mlScore(analysis.mlScore())
                .verdict(analysis.verdict())
                .domainAgeDays(analysis.domainAgeDays())
                .sslValid(analysis.sslValid())
                .gsbResult(analysis.gsbResult() != null ? analysis.gsbResult() : "GSB_UNAVAILABLE")
                .virustotalSummary(analysis.vtSummary() != null ? analysis.vtSummary() : "VT_UNAVAILABLE")
                .staticFlags(analysis.staticFlags())
                .build();

            results.add(entity);
        }
    }

    private String computeOverallVerdict(List<QrResultEntity> results) {
        if (results.isEmpty()) return "SAFE";
        boolean anyDangerous = results.stream().anyMatch(r -> "DANGEROUS".equals(r.getVerdict()));
        if (anyDangerous) return "DANGEROUS";
        boolean anySuspicious = results.stream().anyMatch(r -> "SUSPICIOUS".equals(r.getVerdict()));
        return anySuspicious ? "SUSPICIOUS" : "SAFE";
    }

    private QrResultDto toDto(QrResultEntity e) {
        return new QrResultDto(
            e.getId() != null ? e.getId().toString() : null,
            e.getSessionId().toString(),
            e.getPageNumber(),
            e.getDecodedUrl(),
            e.getThreatScore(),
            e.getMlScore(),
            e.getVerdict(),
            e.getDomainAgeDays(),
            e.getSslValid(),
            e.getGsbResult(),
            e.getVirustotalSummary(),
            e.getStaticFlags(),
            e.getAblationConfig(),
            e.getCreatedAt() != null ? e.getCreatedAt().toString() : null
        );
    }
}
