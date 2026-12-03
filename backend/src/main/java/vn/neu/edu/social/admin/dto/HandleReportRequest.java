package vn.neu.edu.social.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record HandleReportRequest(@NotNull ReportDecision decision,
                                  List<@NotNull ModerationMeasure> measures,
                                  @Size(max = 500) String note,
                                  @Min(1) @Max(365) Integer suspendDays) {    // required with SUSPEND_ACCOUNT

    public HandleReportRequest(ReportDecision decision, List<ModerationMeasure> measures, String note) {
        this(decision, measures, note, null);
    }
}
