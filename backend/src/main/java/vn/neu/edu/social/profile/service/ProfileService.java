package vn.neu.edu.social.profile.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.profile.dto.ProfileResponse;
import vn.neu.edu.social.profile.dto.UpdateProfileRequest;
import vn.neu.edu.social.profile.entity.Faculty;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.MajorRepository;
import vn.neu.edu.social.profile.repository.ProfileRepository;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final ProfileRepository profileRepository;
    private final MajorRepository majorRepository;
    private final FileStorageService fileStorageService;
    private final ProfileAccessPolicy accessPolicy;

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile(AuthUser me) {
        return toFull(load(me.id()), true);
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(Long id, AuthUser viewer) {
        Profile p = load(id);
        if (accessPolicy.isHidden(viewer, p)) {
            throw notFound();
        }
        boolean owner = viewer.id().equals(id);
        return accessPolicy.canViewFull(viewer, p) ? toFull(p, owner) : toRestricted(p);
    }


    @Transactional
    public ProfileResponse updateMyProfile(AuthUser me, UpdateProfileRequest req) {
        Profile p = load(me.id());

        p.setFullName(req.fullName().trim());
        p.setBio(blankToNull(req.bio()));
        p.setClassName(blankToNull(req.className()));
        p.setCohort(req.cohort());
        p.setVisibility(req.visibility());

        if (req.majorId() == null) {
            p.setMajor(null);
        } else {
            p.setMajor(majorRepository.findById(req.majorId())
                    .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Chuyên ngành không tồn tại")));
        }

        if (req.avatarFileId() != null) {
            String oldAvatar = p.getAvatarUrl();
            String nextAvatar = fileStorageService.publishAvatar(req.avatarFileId(), me.id());
            p.setAvatarUrl(nextAvatar);
            if (oldAvatar != null && !oldAvatar.equals(nextAvatar)) {
                fileStorageService.unpublishAvatar(oldAvatar);
            }
        }
        return toFull(p, true);   // changes are flushed when the transaction ends
    }

    // ---------- helpers ----------

    private Profile load(Long id) {
        return profileRepository.findDetailById(id).orElseThrow(this::notFound);
    }

    private ProfileResponse toFull(Profile p, boolean owner) {
        vn.neu.edu.social.profile.entity.Major m = p.getMajor();
        Faculty f = (m != null) ? m.getFaculty() : null;
        return new ProfileResponse(
                p.getAccountId(), p.getFullName(), p.getAvatarUrl(),
                false, owner,
                owner ? p.getAccount().getEmail() : null,
                p.getStudentCode(), p.getBio(),
                m != null ? new LookupItem(m.getId(), m.getCode(), m.getName()) : null,
                f != null ? new LookupItem(f.getId(), f.getCode(), f.getName()) : null,
                p.getClassName(), p.getCohort(), p.getVisibility().name());
    }

    private ProfileResponse toRestricted(Profile p) {
        return new ProfileResponse(p.getAccountId(), p.getFullName(), p.getAvatarUrl(),
                true, false, null, null, null, null, null, null, null, null);
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}