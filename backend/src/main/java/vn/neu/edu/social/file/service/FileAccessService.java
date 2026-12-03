package vn.neu.edu.social.file.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.repository.StoredFileRepository;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;
import vn.neu.edu.social.social.service.SocialGuard;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FileAccessService {

    private final StoredFileRepository fileRepository;
    private final PostRepository postRepository;
    private final PostAccessPolicy postAccessPolicy;
    private final CommentRepository commentRepository;
    private final MessageRepository messageRepository;
    private final SocialGuard socialGuard;

    /** The viewer may download a file they uploaded, or one attached to a post they can see. */
    @Transactional(readOnly = true)
    public StoredFile requireReadable(Long fileId, AuthUser viewer) {
        StoredFile f = fileRepository.findById(fileId).orElseThrow(this::notFound);
        if (f.getUploader().getId().equals(viewer.id()) || viewer.role() == AccountRole.ADMIN) {
            return f;
        }
        boolean viaPost = postRepository.findByAttachmentId(fileId).stream()
                .anyMatch(p -> postAccessPolicy.canView(viewer, p));
        // An image in a comment is readable by whoever can see both the comment and its post
        boolean viaComment = !viaPost
                && commentRepository.findByImageFileIdAndStatus(fileId, CommentStatus.VISIBLE).stream()
                        .filter(c -> socialGuard.isActive(c.getAuthorId()))
                        .filter(c -> c.isAnonymous() || !socialGuard.isBlocked(viewer.id(), c.getAuthorId()))
                        .map(c -> postRepository.findById(c.getPostId()))
                        .flatMap(Optional::stream)
                        .anyMatch(p -> postAccessPolicy.canView(viewer, p));
        // A file sent in chat is readable by every member of that conversation
        if (!viaPost && !viaComment && !messageRepository.isFileSharedWith(f.getId(), viewer.id(), ConversationType.GROUP)) {
            throw notFound();
        }
        return f;
    }

    private AppException notFound() {
        return new AppException(HttpStatus.NOT_FOUND, "Tệp không tồn tại hoặc bạn không có quyền tải");
    }
}