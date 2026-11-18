package vn.neu.edu.social.report.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.neu.edu.social.report.entity.ReportReason;
import vn.neu.edu.social.report.entity.ReportTargetType;

public record ReportRequest(@NotNull ReportTargetType targetType,
                            @NotNull Long targetId,
                            @NotNull ReportReason reason,
                            @Size(max = 1000) String description) {}
