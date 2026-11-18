package vn.neu.edu.social.admin.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.admin.dto.CourseStatisticsResponse;
import vn.neu.edu.social.admin.dto.UserStatisticsResponse;
import vn.neu.edu.social.admin.dto.ViolationStatisticsResponse;
import vn.neu.edu.social.admin.service.AdminStatisticsService;
import vn.neu.edu.social.common.ApiResponse;

import java.time.LocalDate;

/**
 * Statistics reports (thesis 3.5). Dates are ISO (yyyy-MM-dd), both ends inclusive;
 * when omitted the period is open: to = today, from = the beginning. ADMIN only (SecurityConfig).
 */
@RestController
@RequestMapping("/api/admin/statistics")
@RequiredArgsConstructor
public class AdminStatisticsController {

    private final AdminStatisticsService statistics;

    /** 3.5.1 Users by period, optionally for one major. */
    @GetMapping("/users")
    public ApiResponse<UserStatisticsResponse> users(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long majorId) {
        return ApiResponse.ok(statistics.users(from, to, majorId));
    }

    /** 3.5.2 Posts and documents per course, most posts first, with a total row. */
    @GetMapping("/courses")
    public ApiResponse<CourseStatisticsResponse> courses() {
        return ApiResponse.ok(statistics.courses());
    }

    /** 3.5.3 Violation reports received in the period and how they were handled. */
    @GetMapping("/violations")
    public ApiResponse<ViolationStatisticsResponse> violations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(statistics.violations(from, to));
    }
}
