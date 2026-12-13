package vn.neu.edu.social.admin.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.admin.dto.CourseStatisticsResponse;
import vn.neu.edu.social.admin.dto.UserStatisticsResponse;
import vn.neu.edu.social.admin.dto.ViolationStatisticsResponse;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.ProfileRepository;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generates formal Vietnamese PDF reports (Times New Roman, two-column official header,
 * crisp black-bordered tables, Vietnamese number/percentage formatting, and bottom-right signature block).
 * Sized so each single-tab report (users, courses, violations) fits cleanly on a single A4 page.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AdminStatisticsExportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Locale VI_LOCALE = Locale.forLanguageTag("vi-VN");

    private static final Map<String, String> REASON_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> MEASURE_LABELS = new LinkedHashMap<>();

    static {
        REASON_LABELS.put("SPAM", "Spam, quảng cáo");
        REASON_LABELS.put("HARASSMENT", "Quấy rối, xúc phạm");
        REASON_LABELS.put("INAPPROPRIATE", "Nội dung không phù hợp");
        REASON_LABELS.put("MISINFORMATION", "Thông tin sai sự thật");
        REASON_LABELS.put("ACADEMIC_DISHONESTY", "Gian lận học tập");
        REASON_LABELS.put("OTHER", "Lý do khác");

        MEASURE_LABELS.put("HIDE_CONTENT", "Gỡ nội dung");
        MEASURE_LABELS.put("WARN_USER", "Cảnh cáo");
        MEASURE_LABELS.put("SUSPEND_ACCOUNT", "Tạm khóa tài khoản");
        MEASURE_LABELS.put("LOCK_ACCOUNT", "Khóa tài khoản");
        MEASURE_LABELS.put("LOCK_GROUP", "Khóa nhóm");
    }

    private final AdminStatisticsService statistics;
    private final ProfileRepository profileRepository;

    public record ExportedFile(String filename, byte[] bytes) {}

    public ExportedFile export(String type, LocalDate from, LocalDate to, Long majorId, Long adminId) {
        String normalized = (type == null || type.isBlank()) ? "all" : type.trim().toLowerCase(Locale.ROOT);
        if (!List.of("users", "courses", "violations", "all").contains(normalized)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Loại báo cáo không hợp lệ");
        }

        LocalDate today = LocalDate.now();
        String signerName = resolveSignerName(adminId);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // Compact A4 margins so each report tab + signature block fits comfortably on 1 page
            Document doc = new Document(PageSize.A4, 36, 36, 28, 26);
            PdfWriter.getInstance(doc, out);
            doc.open();

            PdfFonts fonts = loadFonts();
            addOfficialHeader(doc, fonts);

            switch (normalized) {
                case "users" -> {
                    UserStatisticsResponse data = statistics.users(from, to, majorId);
                    String majorText = data.majorName() != null ? data.majorName() : "Tất cả chuyên ngành";
                    addTitleBlock(doc, fonts, "BÁO CÁO THỐNG KÊ NGƯỜI DÙNG",
                            formatRange(data.from(), data.to()) + "    |    Chuyên ngành: " + majorText);
                    addUsersContent(doc, fonts, data, false);
                }
                case "courses" -> {
                    CourseStatisticsResponse data = statistics.courses();
                    addTitleBlock(doc, fonts, "BÁO CÁO BÀI VIẾT & TÀI LIỆU THEO HỌC PHẦN",
                            "Phạm vi: Toàn bộ học phần trong hệ thống");
                    addCoursesContent(doc, fonts, data, false);
                }
                case "violations" -> {
                    ViolationStatisticsResponse data = statistics.violations(from, to);
                    addTitleBlock(doc, fonts, "BÁO CÁO TÌNH HÌNH XỬ LÝ VI PHẠM",
                            formatRange(data.from(), data.to()));
                    addViolationsContent(doc, fonts, data, false);
                }
                default -> {
                    UserStatisticsResponse users = statistics.users(from, to, majorId);
                    CourseStatisticsResponse courses = statistics.courses();
                    ViolationStatisticsResponse violations = statistics.violations(from, to);
                    addTitleBlock(doc, fonts, "BÁO CÁO THỐNG KÊ TỔNG HỢP HỆ THỐNG NEU SOCIAL",
                            "Ngày lập báo cáo: " + today.format(DATE_FMT));
                    addUsersContent(doc, fonts, users, true);
                    doc.newPage();
                    addCoursesContent(doc, fonts, courses, true);
                    doc.newPage();
                    addViolationsContent(doc, fonts, violations, true);
                }
            }

            addSignatureBlock(doc, fonts, today, signerName);
            doc.close();

            String slug = switch (normalized) {
                case "users" -> "nguoi-dung";
                case "courses" -> "hoc-phan";
                case "violations" -> "xu-ly-vi-pham";
                default -> "tong-hop";
            };
            String filename = "bao-cao-thong-ke-" + slug + "-" + today.format(FILE_DATE_FMT) + ".pdf";
            return new ExportedFile(filename, out.toByteArray());
        } catch (IOException | DocumentException e) {
            throw new AppException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể tạo file PDF báo cáo");
        }
    }

    // ---------- Official header, title & signature ----------

    private void addOfficialHeader(Document doc, PdfFonts f) throws DocumentException {
        PdfPTable header = new PdfPTable(new float[]{52f, 48f});
        header.setWidthPercentage(100);
        header.setSpacingAfter(12f);

        PdfPCell left = new PdfPCell();
        left.setBorder(Rectangle.NO_BORDER);
        left.setPadding(0);
        left.addElement(centeredPara("ĐẠI HỌC KINH TẾ QUỐC DÂN", f.headerBold, 1.5f));
        left.addElement(centeredPara("Hệ thống mạng xã hội học tập NEU Social", f.headerBold, 1.5f));
        left.addElement(centeredPara("Địa chỉ: 207 Giải Phóng, Hai Bà Trưng, Hà Nội", f.headerBold, 0f));

        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.NO_BORDER);
        right.setPadding(0);
        right.addElement(centeredPara("CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM", f.headerBold, 1.5f));
        right.addElement(centeredPara("Độc lập – Tự do – Hạnh phúc", f.headerBold, 3f));
        right.addElement(centeredPara("*******", f.headerBold, 0f));

        header.addCell(left);
        header.addCell(right);
        doc.add(header);
    }

    private void addTitleBlock(Document doc, PdfFonts f, String title, String metaLine)
            throws DocumentException {
        Paragraph pTitle = new Paragraph(title, f.title);
        pTitle.setAlignment(Element.ALIGN_CENTER);
        pTitle.setSpacingAfter(5f);
        doc.add(pTitle);

        if (metaLine != null && !metaLine.isBlank()) {
            Paragraph pMeta = new Paragraph(metaLine, f.body);
            pMeta.setAlignment(Element.ALIGN_CENTER);
            pMeta.setSpacingAfter(10f);
            doc.add(pMeta);
        }
    }

    private void addSignatureBlock(Document doc, PdfFonts f, LocalDate date, String signerName)
            throws DocumentException {
        PdfPTable sig = new PdfPTable(new float[]{50f, 50f});
        sig.setWidthPercentage(100);
        sig.setSpacingBefore(12f);
        sig.setKeepTogether(true);

        PdfPCell emptyLeft = new PdfPCell(new Phrase(""));
        emptyLeft.setBorder(Rectangle.NO_BORDER);

        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.NO_BORDER);
        right.setPadding(0);
        String dateLine = String.format("Hà Nội, ngày %02d tháng %02d năm %d",
                date.getDayOfMonth(), date.getMonthValue(), date.getYear());
        right.addElement(centeredPara(dateLine, f.body, 4f));
        right.addElement(centeredPara("Người lập báo cáo", f.bold, 16f));
        String shortSig = extractGivenName(signerName);
        if (!shortSig.isBlank()) {
            right.addElement(centeredPara(shortSig, f.italic, 6f));
        }
        right.addElement(centeredPara(signerName, f.italic, 0f));

        sig.addCell(emptyLeft);
        sig.addCell(right);
        doc.add(sig);
    }

    // ---------- Section 1: Users ----------

    private void addUsersContent(Document doc, PdfFonts f, UserStatisticsResponse data, boolean combined)
            throws DocumentException {
        if (combined) {
            addSectionHeading(doc, f, "I. THỐNG KÊ NGƯỜI DÙNG");
            String majorText = data.majorName() != null ? data.majorName() : "Tất cả chuyên ngành";
            addSectionMeta(doc, f, formatRange(data.from(), data.to()) + "    |    Chuyên ngành: " + majorText);
        }
        addSubHeading(doc, f, "1. Tổng quan tài khoản");

        PdfPTable kpi = newTable(new float[]{10f, 36f, 18f, 36f});
        addHeaderCells(kpi, f, "STT", "Chỉ tiêu", "Số lượng", "Ghi chú");
        addRowCells(kpi, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_LEFT},
                "1", "Tài khoản mới trong kỳ", fmtInt(data.newUsers()), "Đăng ký trong kỳ báo cáo");
        addRowCells(kpi, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_LEFT},
                "2", "Đang hoạt động", fmtInt(data.activeUsers()), "Tính đến cuối kỳ");
        addRowCells(kpi, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_LEFT},
                "3", "Bị khóa", fmtInt(data.lockedUsers()), "Tính đến cuối kỳ");
        addRowCells(kpi, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_LEFT},
                "4", "Chưa kích hoạt", fmtInt(data.inactiveUsers()), "Chưa xác thực email");
        doc.add(kpi);

        addSubHeading(doc, f, "2. Người dùng mới theo tháng");
        PdfPTable monthly = newTable(new float[]{12f, 34f, 30f, 24f});
        addHeaderCells(monthly, f, "STT", "Tháng", "Số tài khoản mới", "Tỷ lệ");
        List<UserStatisticsResponse.Monthly> rows = data.monthly();
        long sum = rows.stream().mapToLong(UserStatisticsResponse.Monthly::count).sum();
        if (rows.isEmpty()) {
            addEmptyRow(monthly, f, 4, "Không có dữ liệu trong kỳ này.");
        } else {
            for (int i = 0; i < rows.size(); i++) {
                UserStatisticsResponse.Monthly m = rows.get(i);
                addRowCells(monthly, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_CENTER, Element.ALIGN_CENTER, Element.ALIGN_CENTER},
                        String.valueOf(i + 1), formatMonth(m.month()), fmtInt(m.count()), fmtPct(m.count(), sum));
            }
            addTotalRow(monthly, f, 2, "Tổng cộng",
                    new String[]{fmtInt(sum), sum > 0 ? "100,0%" : "0,0%"});
        }
        doc.add(monthly);
    }

    // ---------- Section 2: Courses ----------

    private void addCoursesContent(Document doc, PdfFonts f, CourseStatisticsResponse data, boolean combined)
            throws DocumentException {
        if (combined) {
            addSectionHeading(doc, f, "II. THỐNG KÊ BÀI VIẾT & TÀI LIỆU THEO HỌC PHẦN");
            addSectionMeta(doc, f, "Phạm vi: Toàn bộ học phần trong hệ thống");
        }
        PdfPTable tbl = newTable(new float[]{6f, 12f, 40f, 10f, 11f, 9f, 12f});
        addHeaderCells(tbl, f, "STT", "Mã học phần", "Tên học phần",
                "Số bài viết", "Tài liệu đính kèm", "Số nhóm", "Lượt tương tác");

        List<CourseStatisticsResponse.Item> items = data.items();
        if (items.isEmpty()) {
            addEmptyRow(tbl, f, 7, "Chưa có học phần nào.");
        } else {
            long sumPosts = 0, sumDocs = 0, sumGroups = 0, sumInteractions = 0;
            for (int i = 0; i < items.size(); i++) {
                CourseStatisticsResponse.Item it = items.get(i);
                sumPosts += it.postCount();
                sumDocs += it.documentCount();
                sumGroups += it.groupCount();
                sumInteractions += it.interactionCount();
                addRowCells(tbl, f,
                        new int[]{Element.ALIGN_CENTER, Element.ALIGN_CENTER, Element.ALIGN_LEFT,
                                Element.ALIGN_CENTER, Element.ALIGN_CENTER, Element.ALIGN_CENTER, Element.ALIGN_CENTER},
                        String.valueOf(i + 1), it.code(), it.name(),
                        fmtInt(it.postCount()), fmtInt(it.documentCount()),
                        fmtInt(it.groupCount()), fmtInt(it.interactionCount()));
            }
            addTotalRow(tbl, f, 3, "Tổng cộng (" + items.size() + " học phần)",
                    new String[]{fmtInt(sumPosts), fmtInt(sumDocs), fmtInt(sumGroups), fmtInt(sumInteractions)});
        }
        doc.add(tbl);
    }

    // ---------- Section 3: Violations ----------

    private void addViolationsContent(Document doc, PdfFonts f, ViolationStatisticsResponse data, boolean combined)
            throws DocumentException {
        if (combined) {
            addSectionHeading(doc, f, "III. THỐNG KÊ TÌNH HÌNH XỬ LÝ VI PHẠM");
            addSectionMeta(doc, f, formatRange(data.from(), data.to()));
        }
        long total = data.total();

        addSubHeading(doc, f, "1. Tổng quan xử lý báo cáo");
        PdfPTable overview = newTable(new float[]{12f, 44f, 24f, 20f});
        addHeaderCells(overview, f, "STT", "Trạng thái xử lý", "Số lượng", "Tỷ lệ");
        addRowCells(overview, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_CENTER},
                "1", "Báo cáo nhận được", fmtInt(total), total > 0 ? "100,0%" : "0,0%");
        addRowCells(overview, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_CENTER},
                "2", "Đã xử lý", fmtInt(data.resolved()), fmtPct(data.resolved(), total));
        addRowCells(overview, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_CENTER},
                "3", "Đã bác bỏ", fmtInt(data.rejected()), fmtPct(data.rejected(), total));
        addRowCells(overview, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_CENTER},
                "4", "Còn chờ xử lý", fmtInt(data.pending()), fmtPct(data.pending(), total));
        doc.add(overview);

        addSubHeading(doc, f, "2. Phân loại theo lý do báo cáo");
        PdfPTable reasons = newTable(new float[]{12f, 44f, 24f, 20f});
        addHeaderCells(reasons, f, "STT", "Lý do báo cáo", "Số lượng", "Tỷ lệ");
        int idx = 0;
        long sumReasons = 0;
        for (Map.Entry<String, Long> e : data.byReason().entrySet()) {
            idx++;
            long val = e.getValue() != null ? e.getValue() : 0L;
            sumReasons += val;
            addRowCells(reasons, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_CENTER},
                    String.valueOf(idx), REASON_LABELS.getOrDefault(e.getKey(), e.getKey()),
                    fmtInt(val), fmtPct(val, total));
        }
        addTotalRow(reasons, f, 2, "Tổng cộng",
                new String[]{fmtInt(sumReasons), total > 0 ? "100,0%" : "0,0%"});
        doc.add(reasons);

        addSubHeading(doc, f, "3. Phân loại theo biện pháp xử lý");
        PdfPTable measures = newTable(new float[]{12f, 52f, 36f});
        addHeaderCells(measures, f, "STT", "Biện pháp xử lý", "Số lượt áp dụng");
        int mIdx = 0;
        long sumMeasures = 0;
        for (Map.Entry<String, Long> e : data.byMeasure().entrySet()) {
            long val = e.getValue() != null ? e.getValue() : 0L;
            if ("LOCK_GROUP".equals(e.getKey()) && val == 0) continue;
            mIdx++;
            sumMeasures += val;
            addRowCells(measures, f, new int[]{Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_CENTER},
                    String.valueOf(mIdx), MEASURE_LABELS.getOrDefault(e.getKey(), e.getKey()), fmtInt(val));
        }
        addTotalRow(measures, f, 2, "Tổng lượt áp dụng", new String[]{fmtInt(sumMeasures)});
        doc.add(measures);
    }

    // ---------- Table & typography helpers ----------

    private void addSectionHeading(Document doc, PdfFonts f, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, f.sectionBold);
        p.setSpacingBefore(6f);
        p.setSpacingAfter(2f);
        doc.add(p);
    }

    private void addSectionMeta(Document doc, PdfFonts f, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, f.italic);
        p.setSpacingAfter(4f);
        doc.add(p);
    }

    private void addSubHeading(Document doc, PdfFonts f, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, f.bold);
        p.setSpacingBefore(3f);
        p.setSpacingAfter(4f);
        doc.add(p);
    }

    private PdfPTable newTable(float[] widths) {
        PdfPTable t = new PdfPTable(widths);
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        t.setSpacingAfter(7f);
        return t;
    }

    private void addHeaderCells(PdfPTable table, PdfFonts f, String... labels) {
        for (String label : labels) {
            PdfPCell c = new PdfPCell(new Phrase(label, f.tableHeader));
            c.setHorizontalAlignment(Element.ALIGN_CENTER);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
            c.setPaddingTop(4.5f);
            c.setPaddingBottom(4.5f);
            c.setPaddingLeft(4f);
            c.setPaddingRight(4f);
            c.setBorderWidth(0.6f);
            c.setBorderColor(Color.BLACK);
            table.addCell(c);
        }
    }

    private void addRowCells(PdfPTable table, PdfFonts f, int[] alignments, String... values) {
        for (int i = 0; i < values.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(values[i] != null ? values[i] : "", f.body));
            c.setHorizontalAlignment(alignments[i]);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
            c.setPaddingTop(3.8f);
            c.setPaddingBottom(3.8f);
            c.setPaddingLeft(5f);
            c.setPaddingRight(5f);
            c.setBorderWidth(0.6f);
            c.setBorderColor(Color.BLACK);
            table.addCell(c);
        }
    }

    private void addTotalRow(PdfPTable table, PdfFonts f, int labelColSpan, String label, String[] totals) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, f.bold));
        labelCell.setColspan(labelColSpan);
        labelCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        labelCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        labelCell.setPaddingTop(4.5f);
        labelCell.setPaddingBottom(4.5f);
        labelCell.setPaddingLeft(5f);
        labelCell.setPaddingRight(5f);
        labelCell.setBorderWidth(0.6f);
        labelCell.setBorderColor(Color.BLACK);
        table.addCell(labelCell);

        for (String val : totals) {
            PdfPCell c = new PdfPCell(new Phrase(val, f.bold));
            c.setHorizontalAlignment(Element.ALIGN_CENTER);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
            c.setPaddingTop(4.5f);
            c.setPaddingBottom(4.5f);
            c.setPaddingLeft(5f);
            c.setPaddingRight(5f);
            c.setBorderWidth(0.6f);
            c.setBorderColor(Color.BLACK);
            table.addCell(c);
        }
    }

    private void addEmptyRow(PdfPTable table, PdfFonts f, int colSpan, String message) {
        PdfPCell c = new PdfPCell(new Phrase(message, f.italic));
        c.setColspan(colSpan);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setPaddingTop(8f);
        c.setPaddingBottom(8f);
        c.setBorderWidth(0.6f);
        c.setBorderColor(Color.BLACK);
        table.addCell(c);
    }

    private static Paragraph centeredPara(String text, Font font, float spacingAfter) {
        Paragraph p = new Paragraph(text, font);
        p.setAlignment(Element.ALIGN_CENTER);
        p.setLeading(font.getSize() + 3f);
        p.setSpacingAfter(spacingAfter);
        return p;
    }

    // ---------- Formatting & font resolution ----------

    private String resolveSignerName(Long adminId) {
        if (adminId == null) return "Quản trị viên hệ thống";
        return profileRepository.findById(adminId)
                .map(Profile::getFullName)
                .filter(n -> n != null && !n.isBlank())
                .orElse("Quản trị viên hệ thống");
    }

    private static String extractGivenName(String fullName) {
        if (fullName == null || fullName.isBlank() || "Quản trị viên hệ thống".equals(fullName)) return "";
        String[] parts = fullName.trim().split("\\s+");
        return parts.length >= 2 ? parts[parts.length - 1] : "";
    }

    private static String formatRange(LocalDate from, LocalDate to) {
        if (from == null && to == null) return "Phạm vi: Toàn bộ thời gian";
        if (from == null) return "Đến ngày: " + to.format(DATE_FMT);
        LocalDate end = to != null ? to : LocalDate.now();
        return "Từ ngày: " + from.format(DATE_FMT) + "     Đến ngày: " + end.format(DATE_FMT);
    }

    private static String formatMonth(String yyyyMm) {
        if (yyyyMm != null && yyyyMm.matches("\\d{4}-\\d{2}")) {
            return "Tháng " + Integer.parseInt(yyyyMm.substring(5, 7)) + "/" + yyyyMm.substring(0, 4);
        }
        return yyyyMm != null ? yyyyMm : "";
    }

    private static String fmtInt(long v) {
        DecimalFormat df = new DecimalFormat("#,##0", new DecimalFormatSymbols(VI_LOCALE));
        return df.format(v);
    }

    private static String fmtPct(long part, long total) {
        double pct = total > 0 ? (part * 100.0) / total : 0.0;
        DecimalFormat df = new DecimalFormat("0.0", new DecimalFormatSymbols(VI_LOCALE));
        return df.format(pct) + "%";
    }

    private record PdfFonts(Font headerBold, Font title, Font sectionBold, Font tableHeader,
                            Font body, Font bold, Font italic) {}

    private static PdfFonts loadFonts() throws IOException, DocumentException {
        BaseFont regular = loadBaseFont(BaseFont.TIMES_ROMAN,
                "C:/Windows/Fonts/times.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSerif-Regular.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf");
        BaseFont bold = loadBaseFont(BaseFont.TIMES_BOLD,
                "C:/Windows/Fonts/timesbd.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf");
        BaseFont italic = loadBaseFont(BaseFont.TIMES_ITALIC,
                "C:/Windows/Fonts/timesi.ttf",
                "/usr/share/fonts/truetype/liberation/LiberationSerif-Italic.ttf",
                "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Italic.ttf");

        return new PdfFonts(
                new Font(bold, 10f, Font.NORMAL, Color.BLACK),
                new Font(bold, 12.5f, Font.NORMAL, Color.BLACK),
                new Font(bold, 11f, Font.NORMAL, Color.BLACK),
                new Font(bold, 9.5f, Font.NORMAL, Color.BLACK),
                new Font(regular, 9.5f, Font.NORMAL, Color.BLACK),
                new Font(bold, 9.5f, Font.NORMAL, Color.BLACK),
                new Font(italic, 9.5f, Font.NORMAL, Color.BLACK)
        );
    }

    private static BaseFont loadBaseFont(String fallbackName, String... candidates) throws IOException, DocumentException {
        for (String path : candidates) {
            if (Files.isRegularFile(Path.of(path))) {
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            }
        }
        log.warn("No Unicode TrueType serif font found on host; falling back to built-in {} (Vietnamese diacritics may be lost). Install fonts-liberation or fonts-dejavu-core.", fallbackName);
        return BaseFont.createFont(fallbackName, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
    }
}
