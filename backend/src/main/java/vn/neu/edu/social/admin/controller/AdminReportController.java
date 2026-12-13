package vn.neu.edu.social.admin.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.admin.dto.AdminReportItem;
import vn.neu.edu.social.admin.dto.HandleReportRequest;
import vn.neu.edu.social.admin.service.AdminQueryService;
import vn.neu.edu.social.admin.service.ReportHandlingService;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.common.Paging;
import vn.neu.edu.social.report.entity.ReportStatus;
import vn.neu.edu.social.report.entity.ReportTargetType;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {

    private final AdminQueryService queries;
    private final ReportHandlingService handling;

    @GetMapping
    public ApiResponse<PageResponse<AdminReportItem>> list(@RequestParam(required = false) ReportStatus status,
                                                           @RequestParam(required = false) ReportTargetType targetType,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(queries.reports(status, targetType, Paging.page(page), Paging.size(size, 50)));
    }

    @PostMapping("/{id}/handle")
    public ApiResponse<Void> handle(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                    @Valid @RequestBody HandleReportRequest req) {
        handling.handle(admin, id, req);
        return ApiResponse.ok(null);
    }
}
