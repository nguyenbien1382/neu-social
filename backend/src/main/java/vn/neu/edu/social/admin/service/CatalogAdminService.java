package vn.neu.edu.social.admin.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.admin.dto.CatalogRequests.CourseRequest;
import vn.neu.edu.social.admin.dto.CatalogRequests.FacultyRequest;
import vn.neu.edu.social.admin.dto.CatalogRequests.MajorRequest;
import vn.neu.edu.social.admin.dto.CatalogRequests.TagRequest;
import vn.neu.edu.social.admin.entity.AdminAction;
import vn.neu.edu.social.admin.repository.CatalogUsageRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.post.dto.TagItem;
import vn.neu.edu.social.post.entity.Tag;
import vn.neu.edu.social.post.repository.TagRepository;
import vn.neu.edu.social.profile.dto.CourseItem;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.profile.dto.MajorItem;
import vn.neu.edu.social.profile.entity.Course;
import vn.neu.edu.social.profile.entity.Faculty;
import vn.neu.edu.social.profile.entity.Major;
import vn.neu.edu.social.profile.repository.CourseRepository;
import vn.neu.edu.social.profile.repository.FacultyRepository;
import vn.neu.edu.social.profile.repository.MajorRepository;

import java.util.Locale;
import java.util.Objects;

/**
 * Faculties, majors, courses and tags, managed by admins instead of migrations. Codes are stored
 * upper-case and must be unique. An entry still in use (by a profile, group, post...) cannot be
 * deleted; it can be renamed. Every change is written to the admin log.
 */
@Service
@RequiredArgsConstructor
public class CatalogAdminService {

    private final FacultyRepository facultyRepository;
    private final MajorRepository majorRepository;
    private final CourseRepository courseRepository;
    private final TagRepository tagRepository;
    private final CatalogUsageRepository usage;
    private final ModerationService moderation;

    // ---------- faculties ----------

    @Transactional
    public LookupItem saveFaculty(AuthUser admin, Long id, FacultyRequest req) {
        Faculty f = id == null ? new Faculty() : facultyRepository.findById(id).orElseThrow(() -> notFound("Khoa"));
        String code = code(req.code());
        boolean exists = id == null
                ? facultyRepository.existsByCodeIgnoreCase(code)
                : facultyRepository.existsByCodeIgnoreCaseAndIdNot(code, id);
        if (exists) throw conflict("Mã khoa đã tồn tại");
        f.setCode(code);
        f.setName(req.name().trim());
        facultyRepository.save(f);
        log(admin, id, "FACULTY", f.getId(), f.getCode() + " - " + f.getName());
        return new LookupItem(f.getId(), f.getCode(), f.getName());
    }

    @Transactional
    public void deleteFaculty(AuthUser admin, Long id) {
        Faculty f = facultyRepository.findById(id).orElseThrow(() -> notFound("Khoa"));
        if (usage.facultyUsage(id) > 0) throw conflict("Khoa còn chuyên ngành hoặc học phần, không thể xóa");
        facultyRepository.delete(f);
        moderation.log(admin, AdminAction.DELETE_CATALOG, "FACULTY", id, null, f.getCode() + " - " + f.getName());
    }

    // ---------- majors ----------

    @Transactional
    public MajorItem saveMajor(AuthUser admin, Long id, MajorRequest req) {
        Major m = id == null ? new Major() : majorRepository.findById(id).orElseThrow(() -> notFound("Chuyên ngành"));
        String code = code(req.code());
        boolean exists = id == null
                ? majorRepository.existsByCodeIgnoreCase(code)
                : majorRepository.existsByCodeIgnoreCaseAndIdNot(code, id);
        if (exists) throw conflict("Mã chuyên ngành đã tồn tại");
        m.setCode(code);
        m.setName(req.name().trim());
        m.setFaculty(facultyRepository.findById(req.facultyId()).orElseThrow(() -> notFound("Khoa")));
        majorRepository.save(m);
        log(admin, id, "MAJOR", m.getId(), m.getCode() + " - " + m.getName());
        return new MajorItem(m.getId(), m.getCode(), m.getName(), m.getFaculty().getId());
    }

    @Transactional
    public void deleteMajor(AuthUser admin, Long id) {
        Major m = majorRepository.findById(id).orElseThrow(() -> notFound("Chuyên ngành"));
        if (usage.majorUsage(id) > 0) throw conflict("Chuyên ngành đang được dùng trong hồ sơ hoặc nhóm, không thể xóa");
        majorRepository.delete(m);
        moderation.log(admin, AdminAction.DELETE_CATALOG, "MAJOR", id, null, m.getCode() + " - " + m.getName());
    }

    // ---------- courses ----------

    @Transactional
    public CourseItem saveCourse(AuthUser admin, Long id, CourseRequest req) {
        Course c = id == null ? new Course() : courseRepository.findById(id).orElseThrow(() -> notFound("Học phần"));
        String code = code(req.code());
        boolean exists = id == null
                ? courseRepository.existsByCodeIgnoreCase(code)
                : courseRepository.existsByCodeIgnoreCaseAndIdNot(code, id);
        if (exists) throw conflict("Mã học phần đã tồn tại");
        c.setCode(code);
        c.setName(req.name().trim());
        c.setCredits(req.credits());
        c.setFaculty(facultyRepository.findById(req.facultyId()).orElseThrow(() -> notFound("Khoa")));
        courseRepository.save(c);
        log(admin, id, "COURSE", c.getId(), c.getCode() + " - " + c.getName());
        return new CourseItem(c.getId(), c.getCode(), c.getName(), c.getFaculty().getId(), c.getCredits());
    }

    @Transactional
    public void deleteCourse(AuthUser admin, Long id) {
        Course c = courseRepository.findById(id).orElseThrow(() -> notFound("Học phần"));
        if (usage.courseUsage(id) > 0) throw conflict("Học phần đang có bài viết hoặc nhóm học tập, không thể xóa");
        courseRepository.delete(c);
        moderation.log(admin, AdminAction.DELETE_CATALOG, "COURSE", id, null, c.getCode() + " - " + c.getName());
    }

    // ---------- tags ----------

    @Transactional
    public TagItem saveTag(AuthUser admin, Long id, TagRequest req) {
        Tag t = id == null ? new Tag() : tagRepository.findById(id).orElseThrow(() -> notFound("Thẻ chủ đề"));
        String name = req.name().trim();
        boolean exists = id == null
                ? tagRepository.existsByNameIgnoreCase(name)
                : tagRepository.existsByNameIgnoreCaseAndIdNot(name, id);
        if (exists) throw conflict("Thẻ chủ đề đã tồn tại");
        t.setName(name);
        tagRepository.save(t);
        log(admin, id, "TAG", t.getId(), t.getName());
        return new TagItem(t.getId(), t.getName());
    }

    @Transactional
    public void deleteTag(AuthUser admin, Long id) {
        Tag t = tagRepository.findById(id).orElseThrow(() -> notFound("Thẻ chủ đề"));
        if (usage.tagUsage(id) > 0) throw conflict("Thẻ chủ đề đang được gắn vào bài viết, không thể xóa");
        tagRepository.delete(t);
        moderation.log(admin, AdminAction.DELETE_CATALOG, "TAG", id, null, t.getName());
    }

    // ---------- helpers ----------

    private void log(AuthUser admin, Long id, String type, Long targetId, String note) {
        moderation.log(admin, id == null ? AdminAction.CREATE_CATALOG : AdminAction.UPDATE_CATALOG,
                type, targetId, null, note);
    }

    private String code(String raw) {
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9_.-]{1,20}")) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Mã chỉ gồm chữ cái không dấu, chữ số và các ký tự _ . -");
        }
        return code;
    }

    private AppException notFound(String what) {
        return new AppException(HttpStatus.NOT_FOUND, what + " không tồn tại");
    }

    private AppException conflict(String message) {
        return new AppException(HttpStatus.CONFLICT, message);
    }
}
