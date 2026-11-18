package vn.neu.edu.social.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Bodies of the admin "Danh mục" endpoints (faculties, majors, courses, tags). */
public final class CatalogRequests {

    private CatalogRequests() {}

    public record FacultyRequest(@NotBlank @Size(max = 20) String code,
                                 @NotBlank @Size(max = 150) String name) {}

    public record MajorRequest(@NotBlank @Size(max = 20) String code,
                               @NotBlank @Size(max = 150) String name,
                               @NotNull Long facultyId) {}

    public record CourseRequest(@NotBlank @Size(max = 20) String code,
                                @NotBlank @Size(max = 200) String name,
                                @NotNull Long facultyId,
                                @NotNull @Min(1) @Max(20) Short credits) {}

    public record TagRequest(@NotBlank @Size(max = 50) String name) {}
}
