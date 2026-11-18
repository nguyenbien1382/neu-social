package vn.neu.edu.social.interaction.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.interaction.entity.SavedPost;
import vn.neu.edu.social.interaction.entity.SavedPostId;
import vn.neu.edu.social.interaction.repository.SavedPostRepository;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.service.PostLookup;
import vn.neu.edu.social.social.service.SocialGuard;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Saving (bookmarking) a post. */
@ExtendWith(MockitoExtension.class)
class SaveServiceTest {

    private static final Long POST_ID = 10L;

    private final AuthUser me = new AuthUser(1L, "sv01@st.neu.edu.vn", AccountRole.USER);
    private final SavedPostId id = new SavedPostId(1L, POST_ID);

    @Mock SavedPostRepository savedPostRepository;
    @Mock PostLookup postLookup;
    @Mock SocialGuard socialGuard;
    @InjectMocks SaveService service;

    @Test
    void save_firstTime_storesTheBookmark() {
        when(postLookup.requireViewable(me, POST_ID)).thenReturn(new Post());
        when(savedPostRepository.existsById(id)).thenReturn(false);

        assertTrue(service.save(me, POST_ID).saved());

        verify(savedPostRepository).save(any(SavedPost.class));
    }

    @Test
    void save_again_changesNothing() {
        when(postLookup.requireViewable(me, POST_ID)).thenReturn(new Post());
        when(savedPostRepository.existsById(id)).thenReturn(true);

        assertTrue(service.save(me, POST_ID).saved());

        verify(savedPostRepository, never()).save(any());
    }

    @Test
    void save_aPostICannotSee_fails() {
        when(postLookup.requireViewable(me, POST_ID))
                .thenThrow(new AppException(HttpStatus.NOT_FOUND, "Bài viết không tồn tại"));

        assertThrows(AppException.class, () -> service.save(me, POST_ID));

        verifyNoInteractions(savedPostRepository);
    }

    @Test
    void unsave_worksWithoutAccessToThePost() {
        when(savedPostRepository.existsById(id)).thenReturn(true);

        assertFalse(service.unsave(me, POST_ID).saved());

        verify(savedPostRepository).deleteById(id);
        verifyNoInteractions(postLookup);
    }
}
