package vn.neu.edu.social.admin.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.admin.dto.CatalogRequests.CourseRequest;
import vn.neu.edu.social.admin.dto.CatalogRequests.FacultyRequest;
import vn.neu.edu.social.admin.dto.CatalogRequests.MajorRequest;
import vn.neu.edu.social.admin.dto.CatalogRequests.TagRequest;
import vn.neu.edu.social.admin.service.CatalogAdminService;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.post.dto.TagItem;
import vn.neu.edu.social.profile.dto.CourseItem;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.profile.dto.MajorItem;

/** Writing the catalogue. Reading it stays on the public GET /api/catalog/... endpoints. */
@RestController
@RequestMapping("/api/admin/catalog")
@RequiredArgsConstructor
public class AdminCatalogController {

    private final CatalogAdminService catalog;

    @PostMapping("/faculties")
    public ApiResponse<LookupItem> createFaculty(@AuthenticationPrincipal AuthUser admin, @Valid @RequestBody FacultyRequest req) {
        return ApiResponse.ok(catalog.saveFaculty(admin, null, req));
    }

    @PutMapping("/faculties/{id}")
    public ApiResponse<LookupItem> updateFaculty(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                                 @Valid @RequestBody FacultyRequest req) {
        return ApiResponse.ok(catalog.saveFaculty(admin, id, req));
    }

    @DeleteMapping("/faculties/{id}")
    public ApiResponse<Void> deleteFaculty(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id) {
        catalog.deleteFaculty(admin, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/majors")
    public ApiResponse<MajorItem> createMajor(@AuthenticationPrincipal AuthUser admin, @Valid @RequestBody MajorRequest req) {
        return ApiResponse.ok(catalog.saveMajor(admin, null, req));
    }

    @PutMapping("/majors/{id}")
    public ApiResponse<MajorItem> updateMajor(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                              @Valid @RequestBody MajorRequest req) {
        return ApiResponse.ok(catalog.saveMajor(admin, id, req));
    }

    @DeleteMapping("/majors/{id}")
    public ApiResponse<Void> deleteMajor(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id) {
        catalog.deleteMajor(admin, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/courses")
    public ApiResponse<CourseItem> createCourse(@AuthenticationPrincipal AuthUser admin, @Valid @RequestBody CourseRequest req) {
        return ApiResponse.ok(catalog.saveCourse(admin, null, req));
    }

    @PutMapping("/courses/{id}")
    public ApiResponse<CourseItem> updateCourse(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                                @Valid @RequestBody CourseRequest req) {
        return ApiResponse.ok(catalog.saveCourse(admin, id, req));
    }

    @DeleteMapping("/courses/{id}")
    public ApiResponse<Void> deleteCourse(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id) {
        catalog.deleteCourse(admin, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/tags")
    public ApiResponse<TagItem> createTag(@AuthenticationPrincipal AuthUser admin, @Valid @RequestBody TagRequest req) {
        return ApiResponse.ok(catalog.saveTag(admin, null, req));
    }

    @PutMapping("/tags/{id}")
    public ApiResponse<TagItem> updateTag(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id,
                                          @Valid @RequestBody TagRequest req) {
        return ApiResponse.ok(catalog.saveTag(admin, id, req));
    }

    @DeleteMapping("/tags/{id}")
    public ApiResponse<Void> deleteTag(@AuthenticationPrincipal AuthUser admin, @PathVariable Long id) {
        catalog.deleteTag(admin, id);
        return ApiResponse.ok(null);
    }
}
