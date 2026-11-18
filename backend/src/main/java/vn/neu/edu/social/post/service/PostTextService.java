package vn.neu.edu.social.post.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.repository.PostHashtagRepository;
import vn.neu.edu.social.social.service.SocialGuard;

import java.util.Collection;
import java.util.Set;

/**
 * What happens to the text of a post or comment after it is saved: the post's #hashtags are indexed,
 * and people @mentioned for the first time are notified.
 */
@Component
@RequiredArgsConstructor
public class PostTextService {

    private final PostHashtagRepository hashtagRepository;
    private final NotificationService notificationService;
    private final PostAccessPolicy accessPolicy;
    private final SocialGuard socialGuard;

    /** After creating or editing a post. oldContent = the text before the edit (null when creating). */
    public void afterPostSaved(AuthUser me, Post post, String oldContent) {
        hashtagRepository.deleteByPostId(post.getId());
        for (String tag : TextEntities.hashtags(post.getContent())) {
            hashtagRepository.insert(post.getId(), tag);
        }
        notifyMentions(me, post, post.getContent(), oldContent, post.isAnonymous(), "một bài viết", Set.of());
    }

    /**
     * After creating or editing a comment on this post. alreadyNotified = people who just got a
     * COMMENT or REPLY notification for the same comment (a second one would be noise).
     */
    public void afterCommentSaved(AuthUser me, Post post, String content, String oldContent, boolean anonymous,
                                  Collection<Long> alreadyNotified) {
        notifyMentions(me, post, content, oldContent, anonymous, "một bình luận", alreadyNotified);
    }

    /**
     * Only people newly mentioned, who are active, not blocked with the writer, and allowed to see the
     * post: a mention never leaks a FRIENDS-only post or a private group to someone outside it.
     */
    private void notifyMentions(AuthUser me, Post post, String content, String oldContent, boolean anonymous,
                                String where, Collection<Long> skip) {
        Set<Long> before = TextEntities.mentionedIds(oldContent);
        for (Long id : TextEntities.mentionedIds(content)) {
            if (before.contains(id) || skip.contains(id) || id.equals(me.id())) continue;
            if (!socialGuard.isActive(id) || socialGuard.isBlocked(me.id(), id)) continue;
            if (!accessPolicy.canView(new AuthUser(id, null, AccountRole.USER), post)) continue;
            if (anonymous) {
                notificationService.notify(id, null, NotificationType.MENTION, "POST", post.getId(),
                        "Một thành viên ẩn danh đã nhắc đến bạn trong " + where);
            } else {
                notificationService.notify(id, me.id(), NotificationType.MENTION, "POST", post.getId(),
                        "đã nhắc đến bạn trong " + where);
            }
        }
    }
}
