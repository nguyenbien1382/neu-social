package vn.neu.edu.social.report.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.report.dto.ReportRequest;
import vn.neu.edu.social.report.dto.ReportedContentResponse;
import vn.neu.edu.social.report.service.ReportService;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping
    public ApiResponse<Void> create(@AuthenticationPrincipal AuthUser me,
                                    @Valid @RequestBody ReportRequest req) {
        reportService.create(me, req);
        return ApiResponse.ok(null);
    }

    /** What the current user reported, still readable after it was hidden or locked. */
    @GetMapping("/{id}/content")
    public ApiResponse<ReportedContentResponse> content(@AuthenticationPrincipal AuthUser me,
                                                        @PathVariable Long id) {
        return ApiResponse.ok(reportService.reportedContent(me, id));
    }
}
