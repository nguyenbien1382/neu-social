package vn.neu.edu.social.post.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.repository.PostRepository;

/** UC06 precondition "người dùng có quyền xem bài viết", in one place. */
@Component
@RequiredArgsConstructor
public class PostLookup {

    private final PostRepository postRepository;
    private final PostAccessPolicy accessPolicy;

    public Post requireViewable(AuthUser viewer, Long postId) {
        return postRepository.findById(postId)
                .filter(p -> accessPolicy.canView(viewer, p))
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND,
                        "Bài viết không tồn tại hoặc bạn không có quyền xem"));
    }
}
