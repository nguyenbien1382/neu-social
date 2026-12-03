package vn.neu.edu.social.admin.service;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.neu.edu.social.admin.dto.CourseStatisticsResponse;
import vn.neu.edu.social.admin.dto.UserStatisticsResponse;
import vn.neu.edu.social.admin.dto.ViolationStatisticsResponse;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.ProfileRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminStatisticsExportServiceTest {

    @Mock
    private AdminStatisticsService statistics;

    @Mock
    private ProfileRepository profileRepository;

    @InjectMocks
    private AdminStatisticsExportService exportService;

    @Test
    void singleTabUsersWithFullYearFitsOnOnePage() throws Exception {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);
        List<UserStatisticsResponse.Monthly> months = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            months.add(new UserStatisticsResponse.Monthly(String.format("2026-%02d", m), m * 3L));
        }
        when(statistics.users(from, to, 4L)).thenReturn(new UserStatisticsResponse(
                from, to, 4L, "Công nghệ thông tin", 234, 220, 11, 3, months));

        AdminStatisticsExportService.ExportedFile file = exportService.export("users", from, to, 4L, null);

        assertThat(file.filename()).startsWith("bao-cao-thong-ke-nguoi-dung-").endsWith(".pdf");
        try (PdfReader reader = new PdfReader(file.bytes())) {
            assertThat(reader.getNumberOfPages()).isEqualTo(1);
            String page1 = new PdfTextExtractor(reader).getTextFromPage(1);
            assertThat(page1).contains("BÁO CÁO THỐNG KÊ NGƯỜI DÙNG");
            assertThat(page1).contains("Chưa kích hoạt");
            assertThat(page1).contains("01/01/2026");
            assertThat(page1).contains("Công nghệ thông tin");
            assertThat(page1).contains("Quản trị viên hệ thống");
        }
    }

    @Test
    void singleTabCoursesWith17CoursesFitsOnOnePage() throws Exception {
        List<CourseStatisticsResponse.Item> courses = List.of(
                new CourseStatisticsResponse.Item(1L, "CNTT1118", "Phân tích và thiết kế thuật toán", 22, 4, 2, 88),
                new CourseStatisticsResponse.Item(2L, "HDH", "Hệ điều hành", 15, 2, 1, 64),
                new CourseStatisticsResponse.Item(3L, "MMT", "Mạng máy tính", 18, 3, 1, 71),
                new CourseStatisticsResponse.Item(4L, "LTWEB", "Lập trình web", 24, 5, 1, 96),
                new CourseStatisticsResponse.Item(5L, "LTJAVA", "Lập trình Java", 20, 3, 1, 82),
                new CourseStatisticsResponse.Item(6L, "CTDL", "Cấu trúc dữ liệu và giải thuật", 31, 6, 1, 142),
                new CourseStatisticsResponse.Item(7L, "NMLT", "Nhập môn lập trình", 14, 2, 0, 50),
                new CourseStatisticsResponse.Item(8L, "TMDT", "Thương mại điện tử", 10, 1, 0, 31),
                new CourseStatisticsResponse.Item(9L, "ERP", "Hệ thống hoạch định nguồn lực doanh nghiệp", 9, 1, 0, 29),
                new CourseStatisticsResponse.Item(10L, "PTTK", "Phân tích và thiết kế hệ thống thông tin", 16, 2, 1, 58),
                new CourseStatisticsResponse.Item(11L, "CSDL", "Cơ sở dữ liệu", 27, 5, 1, 115),
                new CourseStatisticsResponse.Item(12L, "NMTTNT", "Nhập môn trí tuệ nhân tạo", 13, 2, 1, 47),
                new CourseStatisticsResponse.Item(13L, "PTDL", "Phân tích dữ liệu", 17, 3, 1, 62),
                new CourseStatisticsResponse.Item(14L, "HM", "Học máy", 19, 4, 1, 77),
                new CourseStatisticsResponse.Item(15L, "XSTK", "Lý thuyết xác suất và thống kê toán", 23, 4, 1, 91),
                new CourseStatisticsResponse.Item(16L, "TRR", "Toán rời rạc", 12, 1, 0, 40),
                new CourseStatisticsResponse.Item(17L, "TCC", "Toán cao cấp", 18, 2, 1, 66)
        );
        when(statistics.courses()).thenReturn(new CourseStatisticsResponse(courses));

        AdminStatisticsExportService.ExportedFile file = exportService.export("courses", null, null, null, null);

        try (PdfReader reader = new PdfReader(file.bytes())) {
            assertThat(reader.getNumberOfPages()).isEqualTo(1);
        }
    }

    @Test
    void singleTabViolationsWithAllReasonsAndMeasuresFitsOnOnePage() throws Exception {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        Map<String, Long> byReason = new LinkedHashMap<>();
        byReason.put("SPAM", 8L);
        byReason.put("HARASSMENT", 4L);
        byReason.put("INAPPROPRIATE", 2L);
        byReason.put("MISINFORMATION", 2L);
        byReason.put("ACADEMIC_DISHONESTY", 5L);
        byReason.put("OTHER", 1L);
        Map<String, Long> byMeasure = new LinkedHashMap<>();
        byMeasure.put("HIDE_CONTENT", 9L);
        byMeasure.put("WARN_USER", 4L);
        byMeasure.put("SUSPEND_ACCOUNT", 1L);
        byMeasure.put("LOCK_ACCOUNT", 2L);
        byMeasure.put("LOCK_GROUP", 1L);
        when(statistics.violations(from, to)).thenReturn(new ViolationStatisticsResponse(
                from, to, 22, 14, 3, 5, byReason, byMeasure));

        AdminStatisticsExportService.ExportedFile file = exportService.export("violations", from, to, null, null);

        try (PdfReader reader = new PdfReader(file.bytes())) {
            assertThat(reader.getNumberOfPages()).isEqualTo(1);
        }
    }

    @Test
    void exportAllBuildsValidFormalPdfWithThreeCleanPages() throws Exception {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);

        Profile adminProfile = new Profile();
        adminProfile.setFullName("Nguyễn Quản Trị");
        when(profileRepository.findById(1L)).thenReturn(Optional.of(adminProfile));

        when(statistics.users(from, to, null)).thenReturn(new UserStatisticsResponse(
                from, to, null, null, 39, 76, 3, 3,
                List.of(new UserStatisticsResponse.Monthly("2026-11", 39))));
        when(statistics.courses()).thenReturn(new CourseStatisticsResponse(List.of(
                new CourseStatisticsResponse.Item(1L, "CTDL", "Cấu trúc dữ liệu và giải thuật", 25, 4, 2, 110))));
        Map<String, Long> byReason = new LinkedHashMap<>();
        byReason.put("SPAM", 6L);
        byReason.put("HARASSMENT", 3L);
        Map<String, Long> byMeasure = new LinkedHashMap<>();
        byMeasure.put("HIDE_CONTENT", 5L);
        byMeasure.put("LOCK_GROUP", 0L);
        when(statistics.violations(from, to)).thenReturn(new ViolationStatisticsResponse(
                from, to, 9, 6, 1, 2, byReason, byMeasure));

        AdminStatisticsExportService.ExportedFile file = exportService.export("all", from, to, null, 1L);

        assertThat(file.filename()).startsWith("bao-cao-thong-ke-tong-hop-").endsWith(".pdf");
        assertThat(new String(file.bytes(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        try (PdfReader reader = new PdfReader(file.bytes())) {
            assertThat(reader.getNumberOfPages()).isEqualTo(3);
            StringBuilder text = new StringBuilder();
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int p = 1; p <= reader.getNumberOfPages(); p++) {
                text.append(extractor.getTextFromPage(p)).append('\n');
            }
            String full = text.toString();
            assertThat(full).contains("CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM");
            assertThat(full).contains("BÁO CÁO THỐNG KÊ TỔNG HỢP");
            assertThat(full).contains("CTDL");
            assertThat(full).contains("Người lập báo cáo");
            assertThat(full).contains("Nguyễn Quản Trị");
        }
    }

    @Test
    void exportRejectsUnknownType() {
        assertThatThrownBy(() -> exportService.export("invalid", null, null, null, null))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Loại báo cáo không hợp lệ");
    }
}
