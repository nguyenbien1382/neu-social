package vn.neu.edu.social.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record HandleReportRequest(@NotNull ReportDecision decision,
                                  List<ModerationMeasure> measures,
                                  @Size(max = 500) String note) {}
