package vn.neu.edu.social.interaction.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.interaction.dto.SaveResponse;
import vn.neu.edu.social.interaction.entity.SavedPost;
import vn.neu.edu.social.interaction.entity.SavedPostId;
import vn.neu.edu.social.interaction.repository.SavedPostRepository;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.service.SocialGuard;

/** Saving (bookmarking) posts. Private to the user: no notification, no public count. */
@Service
@RequiredArgsConstructor
public class SaveService {

    private final SavedPostRepository savedPostRepository;
    private final PostLookup postLookup;
    private final SocialGuard socialGuard;

    @Transactional
    public SaveResponse save(AuthUser me, Long postId) {
        socialGuard.requireActive(me.id());
        postLookup.requireViewable(me, postId);

        SavedPostId id = new SavedPostId(me.id(), postId);
        if (!savedPostRepository.existsById(id)) {
            savedPostRepository.save(new SavedPost(id));
        }
        return new SaveResponse(true);
    }

    /**
     * No visibility check: a user may always remove a bookmark, even after losing access to the post
     * (it is already hidden from their "Saved" feed, but the row should still be deletable).
     */
    @Transactional
    public SaveResponse unsave(AuthUser me, Long postId) {
        SavedPostId id = new SavedPostId(me.id(), postId);
        if (savedPostRepository.existsById(id)) {
            savedPostRepository.deleteById(id);
        }
        return new SaveResponse(false);
    }
}
