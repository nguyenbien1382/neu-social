package vn.neu.edu.social.profile.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.post.dto.TagItem;
import vn.neu.edu.social.post.repository.TagRepository;
import vn.neu.edu.social.profile.dto.CourseItem;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.profile.dto.MajorItem;
import vn.neu.edu.social.profile.entity.Course;
import vn.neu.edu.social.profile.repository.CourseRepository;
import vn.neu.edu.social.profile.repository.FacultyRepository;
import vn.neu.edu.social.profile.repository.MajorRepository;

import java.util.List;

@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final FacultyRepository facultyRepository;
    private final MajorRepository majorRepository;
    private final CourseRepository courseRepository;
    private final TagRepository tagRepository;


    @GetMapping("/faculties")
    public ApiResponse<List<LookupItem>> faculties() {
        return ApiResponse.ok(facultyRepository.findAllByOrderByNameAsc().stream()
                .map(f -> new LookupItem(f.getId(), f.getCode(), f.getName())).toList());
    }

    @GetMapping("/majors")
    @Transactional(readOnly = true)
    public ApiResponse<List<MajorItem>> majors() {
        return ApiResponse.ok(majorRepository.findAllByOrderByNameAsc().stream()
                .map(m -> new MajorItem(m.getId(), m.getCode(), m.getName(), m.getFaculty().getId()))
                .toList());
    }

    @GetMapping("/courses")
    @Transactional(readOnly = true)
    public ApiResponse<List<CourseItem>> courses(@RequestParam(required = false) Long facultyId) {
        List<Course> list = (facultyId == null)
                ? courseRepository.findAllByOrderByNameAsc()
                : courseRepository.findByFacultyIdOrderByNameAsc(facultyId);
        return ApiResponse.ok(list.stream()
                .map(c -> new CourseItem(c.getId(), c.getCode(), c.getName(),
                        c.getFaculty().getId(), c.getCredits()))
                .toList());
    }

    @GetMapping("/tags")
    public ApiResponse<List<TagItem>> tags() {
        return ApiResponse.ok(tagRepository.findAllByOrderByNameAsc().stream()
                .map(t -> new TagItem(t.getId(), t.getName())).toList());
    }

}
