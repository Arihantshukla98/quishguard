package com.quishguard.sentinel.service;

import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.HorizontalAlignment;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import com.quishguard.sentinel.entity.QrResultEntity;
import com.quishguard.sentinel.entity.ScanSessionEntity;
import com.quishguard.sentinel.exception.ScanNotFoundException;
import com.quishguard.sentinel.repository.QrResultRepository;
import com.quishguard.sentinel.repository.ScanSessionRepository;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * ReportService — compact 1-2 page professional PDF via iText 7.
 * Layout: Header bar → Meta strip → Summary table → QR findings inline → Footer seal.
 * No page breaks between QR codes; everything flows naturally on A4.
 */
@Service
public class ReportService {

    private static final DeviceRgb COLOR_HEADER_BG  = new DeviceRgb(10,  15,  30);   // near-black navy
    private static final DeviceRgb COLOR_ACCENT      = new DeviceRgb(34, 211, 238);   // cyan accent
    private static final DeviceRgb COLOR_DANGER      = new DeviceRgb(239,  68,  68);  // red
    private static final DeviceRgb COLOR_WARNING     = new DeviceRgb(245, 158,  11);  // amber
    private static final DeviceRgb COLOR_SAFE        = new DeviceRgb( 34, 197,  94);  // green
    private static final DeviceRgb COLOR_LABEL       = new DeviceRgb(100, 116, 139);  // slate-500
    private static final DeviceRgb COLOR_DIVIDER     = new DeviceRgb( 30,  41,  59);  // slate-800
    private static final DeviceRgb COLOR_ROW_ALT     = new DeviceRgb( 15,  23,  42);  // very dark bg

    private final ScanSessionRepository sessionRepository;
    private final QrResultRepository    qrResultRepository;

    public ReportService(ScanSessionRepository sessionRepository,
                         QrResultRepository qrResultRepository) {
        this.sessionRepository = sessionRepository;
        this.qrResultRepository = qrResultRepository;
    }

    // ─────────────────────────────────────────────────────────────────────────
    public byte[] generateReport(UUID sessionId) {
        ScanSessionEntity session = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new ScanNotFoundException("Session not found: " + sessionId));

        List<QrResultEntity> qrResults =
            qrResultRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try (PdfDocument pdf = new PdfDocument(new PdfWriter(baos));
             Document doc = new Document(pdf, PageSize.A4)) {

            doc.setMargins(0, 0, 36, 0);

            // ── 1. HEADER BAR ────────────────────────────────────────────────
            addHeaderBar(doc, session, sessionId);

            // ── 2. META STRIP (date · file · scan-id) ────────────────────────
            doc.setLeftMargin(40);
            doc.setRightMargin(40);
            addMetaStrip(doc, session, sessionId);

            // ── 3. SUMMARY TABLE ─────────────────────────────────────────────
            addSectionTitle(doc, "Scan Summary");
            addSummaryTable(doc, session, qrResults);

            // ── 4. QR FINDINGS (inline, no page break) ───────────────────────
            if (!qrResults.isEmpty()) {
                addSectionTitle(doc, "QR Code Findings");
                for (int i = 0; i < qrResults.size(); i++) {
                    addQrFinding(doc, qrResults.get(i), i + 1);
                }
            }

            // ── 5. FOOTER SEAL ────────────────────────────────────────────────
            addFooterSeal(doc, sessionId);

        } catch (Exception e) {
            throw new RuntimeException("Failed to generate PDF report: " + e.getMessage(), e);
        }

        return baos.toByteArray();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // HEADER BAR
    // ─────────────────────────────────────────────────────────────────────────
    private void addHeaderBar(Document doc, ScanSessionEntity session, UUID sessionId) {
        String verdict = verdict(session.getOverallVerdict());
        DeviceRgb verdictColor = verdictColor(verdict);

        // Full-width colored top bar
        Table header = new Table(UnitValue.createPercentArray(new float[]{70, 30}))
            .setWidth(UnitValue.createPercentValue(100))
            .setBackgroundColor(COLOR_HEADER_BG)
            .setMarginBottom(0);

        // Left: branding
        Cell left = new Cell()
            .setBorder(Border.NO_BORDER)
            .setPaddingTop(22).setPaddingBottom(18).setPaddingLeft(40)
            .setVerticalAlignment(VerticalAlignment.MIDDLE);
        left.add(new Paragraph("QR Safe")
            .setFontSize(18).setBold()
            .setFontColor(ColorConstants.WHITE)
            .setMarginBottom(2));
        left.add(new Paragraph("Smart QR Threat Detection System")
            .setFontSize(9)
            .setFontColor(new DeviceRgb(148, 163, 184)));
        header.addCell(left);

        // Right: verdict badge
        Cell right = new Cell()
            .setBorder(Border.NO_BORDER)
            .setPaddingTop(18).setPaddingBottom(18).setPaddingRight(40)
            .setVerticalAlignment(VerticalAlignment.MIDDLE)
            .setTextAlignment(TextAlignment.RIGHT);
        right.add(new Paragraph(verdict)
            .setFontSize(12).setBold()
            .setFontColor(verdictColor)
            .setTextAlignment(TextAlignment.RIGHT));
        right.add(new Paragraph("OVERALL VERDICT")
            .setFontSize(7)
            .setFontColor(COLOR_LABEL)
            .setTextAlignment(TextAlignment.RIGHT));
        header.addCell(right);

        doc.add(header);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // META STRIP
    // ─────────────────────────────────────────────────────────────────────────
    private void addMetaStrip(Document doc, ScanSessionEntity session, UUID sessionId) {
        String scanId = "QG-" + sessionId.toString().substring(0, 8).toUpperCase();
        String date   = session.getCreatedAt() != null
            ? session.getCreatedAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")) : "N/A";
        String file   = session.getFilenameOriginal() != null
            ? session.getFilenameOriginal() : "N/A";

        Table meta = new Table(UnitValue.createPercentArray(new float[]{33, 33, 34}))
            .setWidth(UnitValue.createPercentValue(100))
            .setMarginTop(14).setMarginBottom(6);

        meta.addCell(metaCell("SCAN DATE", date, false));
        meta.addCell(metaCell("DOCUMENT",  file,  false));
        meta.addCell(metaCell("SCAN ID",   scanId, true));

        doc.add(meta);
        doc.add(divider());
    }

    private Cell metaCell(String label, String value, boolean rightAlign) {
        TextAlignment align = rightAlign ? TextAlignment.RIGHT : TextAlignment.LEFT;
        Cell c = new Cell().setBorder(Border.NO_BORDER);
        c.add(new Paragraph(label).setFontSize(7).setFontColor(COLOR_LABEL)
            .setTextAlignment(align).setMarginBottom(2));
        c.add(new Paragraph(value).setFontSize(9).setBold().setFontColor(ColorConstants.WHITE)
            .setTextAlignment(align));
        return c;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SUMMARY TABLE
    // ─────────────────────────────────────────────────────────────────────────
    private void addSummaryTable(Document doc, ScanSessionEntity session,
                                 List<QrResultEntity> qrResults) {
        long dangerous  = qrResults.stream().filter(q -> "DANGEROUS".equals(q.getVerdict())).count();
        long suspicious = qrResults.stream().filter(q -> "SUSPICIOUS".equals(q.getVerdict())).count();
        long safe       = qrResults.stream().filter(q -> "SAFE".equals(q.getVerdict())).count();

        Table t = new Table(UnitValue.createPercentArray(new float[]{25, 25, 25, 25}))
            .setWidth(UnitValue.createPercentValue(100))
            .setMarginTop(6).setMarginBottom(10);

        t.addCell(statCell("QR Codes",  String.valueOf(session.getQrCount() != null ? session.getQrCount() : 0), new DeviceRgb(255, 255, 255)));
        t.addCell(statCell("Dangerous", String.valueOf(dangerous),  dangerous  > 0 ? COLOR_DANGER  : COLOR_SAFE));
        t.addCell(statCell("Suspicious",String.valueOf(suspicious), suspicious > 0 ? COLOR_WARNING : COLOR_SAFE));
        t.addCell(statCell("Latency",   (session.getLatencyMs() != null ? session.getLatencyMs() : 0) + " ms", COLOR_ACCENT));

        doc.add(t);

        // Additional details row
        Table details = new Table(UnitValue.createPercentArray(new float[]{50, 50}))
            .setWidth(UnitValue.createPercentValue(100))
            .setMarginBottom(8);

        addDetailRow(details, "ML Model", "Random Forest (100 trees · 13 URL features)", true);
        addDetailRow(details, "Detection Accuracy", "96.8%", false);
        addDetailRow(details, "External APIs", "Google Safe Browsing · VirusTotal · RDAP", true);
        addDetailRow(details, "Pages Scanned",
            String.valueOf(session.getPagesScanned() != null ? session.getPagesScanned() : 1), false);

        doc.add(details);
        doc.add(divider());
    }

    private Cell statCell(String label, String value, com.itextpdf.kernel.colors.Color valueColor) {
        Cell c = new Cell()
            .setBackgroundColor(COLOR_ROW_ALT)
            .setBorder(new SolidBorder(COLOR_DIVIDER, 1))
            .setPadding(10).setTextAlignment(TextAlignment.CENTER);
        c.add(new Paragraph(value).setFontSize(20).setBold().setFontColor(valueColor).setMarginBottom(2));
        c.add(new Paragraph(label).setFontSize(7).setFontColor(COLOR_LABEL));
        return c;
    }

    private void addDetailRow(Table t, String label, String value, boolean shade) {
        DeviceRgb bg = shade ? COLOR_ROW_ALT : new DeviceRgb(8, 12, 24);
        t.addCell(new Cell().add(new Paragraph(label).setFontSize(8).setBold()
            .setFontColor(COLOR_LABEL))
            .setBackgroundColor(bg).setBorder(Border.NO_BORDER).setPaddingLeft(4).setPaddingTop(5).setPaddingBottom(5));
        t.addCell(new Cell().add(new Paragraph(value).setFontSize(8)
            .setFontColor(ColorConstants.WHITE))
            .setBackgroundColor(bg).setBorder(Border.NO_BORDER).setPaddingTop(5).setPaddingBottom(5));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PER-QR FINDING BLOCK (compact, inline)
    // ─────────────────────────────────────────────────────────────────────────
    private void addQrFinding(Document doc, QrResultEntity qr, int index) {
        String qrVerdict = verdict(qr.getVerdict());
        DeviceRgb vc = verdictColor(qrVerdict);

        // Title row
        Table titleRow = new Table(UnitValue.createPercentArray(new float[]{70, 30}))
            .setWidth(UnitValue.createPercentValue(100))
            .setMarginTop(8).setMarginBottom(3);

        Cell titleLeft = new Cell().setBorder(Border.NO_BORDER);
        titleLeft.add(new Paragraph("QR Code #" + index
            + (qr.getPageNumber() != null ? "  ·  Page " + qr.getPageNumber() : ""))
            .setFontSize(10).setBold().setFontColor(ColorConstants.WHITE));
        titleLeft.add(new Paragraph(qr.getDecodedUrl() != null ? qr.getDecodedUrl() : "N/A")
            .setFontSize(7).setFontColor(COLOR_ACCENT));
        titleRow.addCell(titleLeft);

        Cell titleRight = new Cell().setBorder(Border.NO_BORDER)
            .setVerticalAlignment(VerticalAlignment.MIDDLE).setTextAlignment(TextAlignment.RIGHT);
        titleRight.add(new Paragraph(qrVerdict).setFontSize(9).setBold().setFontColor(vc)
            .setTextAlignment(TextAlignment.RIGHT));
        titleRight.add(new Paragraph("Score: " + (qr.getThreatScore() != null ? qr.getThreatScore() : 0) + "/100")
            .setFontSize(8).setFontColor(COLOR_LABEL).setTextAlignment(TextAlignment.RIGHT));
        titleRow.addCell(titleRight);
        doc.add(titleRow);

        // Details inline table (5 cols — no ML Score)
        Table details = new Table(UnitValue.createPercentArray(new float[]{20, 20, 20, 20, 20}))
            .setWidth(UnitValue.createPercentValue(100))
            .setMarginBottom(4);

        details.addCell(inlineCell("SSL",
            Boolean.TRUE.equals(qr.getSslValid()) ? "✓ Valid" : "✗ Invalid",
            Boolean.TRUE.equals(qr.getSslValid()) ? COLOR_SAFE : COLOR_DANGER));
        details.addCell(inlineCell("Domain Age",
            qr.getDomainAgeDays() != null ? qr.getDomainAgeDays() + " days" : "Unknown",
            qr.getDomainAgeDays() != null && qr.getDomainAgeDays() < 30 ? COLOR_DANGER : new DeviceRgb(255, 255, 255)));
        details.addCell(inlineCell("Google SB",
            qr.getGsbResult() != null ? qr.getGsbResult() : "N/A",
            "MALICIOUS".equals(qr.getGsbResult()) ? COLOR_DANGER : COLOR_SAFE));
        details.addCell(inlineCell("VirusTotal",
            qr.getVirustotalSummary() != null ? qr.getVirustotalSummary() : "N/A"));
        details.addCell(inlineCell("Flags",
            qr.getStaticFlags() != null && !qr.getStaticFlags().isEmpty()
                ? String.join(", ", qr.getStaticFlags()) : "None",
            qr.getStaticFlags() != null && !qr.getStaticFlags().isEmpty() ? COLOR_WARNING : COLOR_SAFE));
        doc.add(details);

        // Thin separator
        doc.add(new Paragraph("")
            .setBorderBottom(new SolidBorder(COLOR_DIVIDER, 0.5f))
            .setMarginBottom(2));
    }

    private Cell inlineCell(String label, String value) {
        return inlineCell(label, value, ColorConstants.WHITE);
    }

    private Cell inlineCell(String label, String value, com.itextpdf.kernel.colors.Color valueColor) {
        Cell c = new Cell()
            .setBackgroundColor(COLOR_ROW_ALT)
            .setBorder(new SolidBorder(COLOR_DIVIDER, 0.5f))
            .setPadding(6);
        c.add(new Paragraph(label).setFontSize(6).setFontColor(COLOR_LABEL).setMarginBottom(1));
        c.add(new Paragraph(value).setFontSize(7.5f).setBold().setFontColor(valueColor));
        return c;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // FOOTER SEAL
    // ─────────────────────────────────────────────────────────────────────────
    private void addFooterSeal(Document doc, UUID sessionId) {
        String scanId = "QG-" + sessionId.toString().substring(0, 8).toUpperCase();
        String generated = LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm 'UTC'"));

        doc.add(divider());
        Table footer = new Table(UnitValue.createPercentArray(new float[]{50, 50}))
            .setWidth(UnitValue.createPercentValue(100))
            .setMarginTop(8);

        Cell fl = new Cell().setBorder(Border.NO_BORDER);
        fl.add(new Paragraph("✓  Verified by QR Safe")
            .setFontSize(8).setBold().setFontColor(COLOR_SAFE));
        fl.add(new Paragraph("Scan ID: " + scanId)
            .setFontSize(7).setFontColor(COLOR_LABEL));
        footer.addCell(fl);

        Cell fr = new Cell().setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT);
        fr.add(new Paragraph("Generated: " + generated)
            .setFontSize(7).setFontColor(COLOR_LABEL).setTextAlignment(TextAlignment.RIGHT));
        fr.add(new Paragraph("qrsafe.app  ·  Confidential")
            .setFontSize(7).setFontColor(COLOR_DIVIDER).setTextAlignment(TextAlignment.RIGHT));
        footer.addCell(fr);

        doc.add(footer);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────────────────────────────────
    private void addSectionTitle(Document doc, String title) {
        doc.add(new Paragraph(title.toUpperCase())
            .setFontSize(7.5f).setBold().setFontColor(COLOR_ACCENT)
            .setCharacterSpacing(1.2f)
            .setMarginTop(12).setMarginBottom(4));
    }

    private Paragraph divider() {
        return new Paragraph("")
            .setBorderBottom(new SolidBorder(COLOR_DIVIDER, 0.8f))
            .setMarginBottom(0);
    }

    private String verdict(String v) {
        return v != null ? v : "SAFE";
    }

    private DeviceRgb verdictColor(String verdict) {
        return switch (verdict) {
            case "DANGEROUS"  -> COLOR_DANGER;
            case "SUSPICIOUS" -> COLOR_WARNING;
            default           -> COLOR_SAFE;
        };
    }
}
