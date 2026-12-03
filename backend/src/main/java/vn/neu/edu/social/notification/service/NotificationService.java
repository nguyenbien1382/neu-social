package vn.neu.edu.social.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.realtime.RealtimeEvent;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.dto.NotificationResponse;
import vn.neu.edu.social.notification.dto.NotificationSetting;
import vn.neu.edu.social.notification.entity.Notification;
import vn.neu.edu.social.notification.entity.NotificationActor;
import vn.neu.edu.social.notification.entity.NotificationPreference;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.repository.NotificationActorRepository;
import vn.neu.edu.social.notification.repository.NotificationPreferenceRepository;
import vn.neu.edu.social.notification.repository.NotificationRepository;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int TARGET_CHUNK_SIZE = 5000;

    /** Warnings and report results are a record the user should keep, even when what they point at is gone. */
    private static final EnumSet<NotificationType> SYSTEM = EnumSet.of(NotificationType.WARNING, NotificationType.REPORT_RESULT);

    /**
     * Kinds that collapse into one row per target while unread: "A và 4 người khác đã thích bài viết của bạn".
     * The others (requests, replies with their text, mentions...) each stay on their own.
     */
    private static final EnumSet<NotificationType> GROUPABLE = EnumSet.of(
            NotificationType.LIKE, NotificationType.COMMENT, NotificationType.SHARE, NotificationType.FOLLOW);

    /** Kinds a user may switch off in the settings. Warnings, report results and messages always arrive. */
    public static final List<NotificationType> CONFIGURABLE = List.of(
            NotificationType.FRIEND_REQUEST, NotificationType.FRIEND_ACCEPTED, NotificationType.FOLLOW,
            NotificationType.LIKE, NotificationType.COMMENT, NotificationType.REPLY, NotificationType.SHARE,
            NotificationType.MENTION, NotificationType.ANSWER_ACCEPTED, NotificationType.GROUP);

    private final NotificationRepository notificationRepository;
    private final NotificationActorRepository actorRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final CommentRepository commentRepository;
    private final BlockRepository blockRepository;
    private final RealtimePublisher publisher;
    private final UserCardMapper userCards;

    /**
     * Saves a notification and pushes it live. The content is only the action, e.g. "đã gửi cho bạn
     * lời mời kết bạn": the client puts the actor's current name in front of it, so a renamed user
     * shows up with their new name. Notifications without an actor carry a full sentence instead.
     */
    @Transactional
    public void notify(Long recipientId, Long actorId, NotificationType type,
                       String targetType, Long targetId, String action) {
        notify(recipientId, actorId, type, targetType, targetId, action, action);
    }

    /**
     * groupedAction is the text once several people are behind the notification (a comment's preview
     * belongs to one comment, so "đã bình luận về bài viết của bạn" is used instead).
     */
    @Transactional
    public void notify(Long recipientId, Long actorId, NotificationType type,
                       String targetType, Long targetId, String action, String groupedAction) {
        if (actorId != null && actorId.equals(recipientId)) {
            return;                               // never notify yourself
        }
        if (!isEnabled(recipientId, type)) {
            return;                               // turned off in the settings
        }

        boolean groupable = actorId != null && GROUPABLE.contains(type)
                && (type == NotificationType.FOLLOW || targetType != null);
        if (groupable) {
            String lockKey = (type == NotificationType.FOLLOW)
                    ? recipientId + ":" + type.name()
                    : recipientId + ":" + type.name() + ":" + targetType + ":" + targetId;
            notificationRepository.lockGroupKey(lockKey);

            Optional<Notification> existing = (type == NotificationType.FOLLOW)
                    ? notificationRepository.findFirstByRecipientIdAndTypeAndReadFalseAndActorIdIsNotNullOrderByIdDesc(
                            recipientId, type)
                    : notificationRepository
                            .findFirstByRecipientIdAndTypeAndTargetTypeAndTargetIdAndReadFalseAndActorIdIsNotNullOrderByIdDesc(
                                    recipientId, type, targetType, targetId);
            if (existing.isPresent()) {
                Notification current = existing.get();
                // Backfill legacy pre-grouping row's sole actor if needed
                if (current.getActorId() != null) {
                    actorRepository.insertIgnore(current.getId(), current.getActorId());
                }
                if (actorRepository.insertIgnore(current.getId(), actorId) == 0) {
                    return;                       // already counted in this notification
                }
                current.setActorId(actorId);
                current.setTargetType(targetType);
                current.setTargetId(targetId);
                current.setActorCount(current.getActorCount() + 1);
                String text = groupedAction == null ? action : groupedAction;
                current.setContent(text.length() > 500 ? text.substring(0, 500) : text);
                current.setCreatedAt(LocalDateTime.now());
                publisher.publish(List.of(recipientId), RealtimeEvent.notification());
                return;
            }
        }

        Notification n = new Notification();
        n.setRecipientId(recipientId);
        n.setActorId(actorId);
        n.setType(type);
        n.setTargetType(targetType);
        n.setTargetId(targetId);
        n.setContent(action.length() > 500 ? action.substring(0, 500) : action);
        n.setActorCount(1);
        notificationRepository.save(n);
        if (groupable) {
            actorRepository.insertIgnore(n.getId(), actorId);
        }
        publisher.publish(List.of(recipientId), RealtimeEvent.notification());
    }

    /** Undo a notification, e.g. when a like is removed. In a grouped one only this actor is taken out. */
    @Transactional
    public void remove(Long recipientId, Long actorId, NotificationType type, String targetType, Long targetId) {
        boolean changed = false;
        for (Notification n : notificationRepository.findByRecipientIdAndTypeAndTargetTypeAndTargetId(
                recipientId, type, targetType, targetId)) {
            List<Long> actors = actorsOf(n);
            if (!actors.contains(actorId)) continue;
            changed = true;
            if (actors.size() <= 1) {
                notificationRepository.delete(n);
                continue;
            }
            actorRepository.deleteById(new NotificationActor.Id(n.getId(), actorId));
            actors.remove(actorId);
            n.setActorCount(actors.size());
            if (actorId.equals(n.getActorId())) {
                n.setActorId(actors.get(actors.size() - 1));     // the latest one left
            }
        }
        if (changed) {
            publisher.publish(List.of(recipientId), RealtimeEvent.notification());
        }
    }

    /** Rows created before grouping existed have no actor rows: their only actor is actorId. */
    private List<Long> actorsOf(Notification n) {
        List<Long> actors = new ArrayList<>(actorRepository.findActorIds(n.getId()));
        if (actors.isEmpty() && n.getActorId() != null) actors.add(n.getActorId());
        return actors;
    }

    @Transactional
    public void removeFriendRequest(Long recipientId, Long actorId) {
        notificationRepository.deleteByRecipientIdAndActorIdAndType(
                recipientId, actorId, NotificationType.FRIEND_REQUEST);
        publisher.publish(List.of(recipientId), RealtimeEvent.notification());
    }

    /** Removes only the pending join-request notification for this group (leaves deadline/invite notifications alone). */
    @Transactional
    public void removeGroupJoinRequest(Long recipientId, Long actorId, Long groupId) {
        if (notificationRepository.deleteGroupJoinRequest(recipientId, actorId, NotificationType.GROUP, groupId) > 0) {
            publisher.publish(List.of(recipientId), RealtimeEvent.notification());
        }
    }

    /**
     * What these notifications point at was deleted for good (a post, a group): opening them would only
     * give "not found". Likes, comments, requests... about it are deleted; warnings and report results
     * stay but lose their link (with no target and no actor the client opens nothing).
     */
    @Transactional
    public void forgetTargets(String targetType, Collection<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) return;
        List<Long> all = List.copyOf(targetIds);
        for (int i = 0; i < all.size(); i += TARGET_CHUNK_SIZE) {
            List<Long> chunk = all.subList(i, Math.min(i + TARGET_CHUNK_SIZE, all.size()));
            notificationRepository.deleteByTargets(targetType, chunk, EnumSet.complementOf(SYSTEM));
            notificationRepository.unlinkTargets(targetType, chunk, SYSTEM);
        }
    }

    // ---------- settings ----------

    public boolean isEnabled(Long accountId, NotificationType type) {
        if (!CONFIGURABLE.contains(type)) return true;
        return preferenceRepository.findById(new NotificationPreference.Id(accountId, type.name()))
                .map(NotificationPreference::isEnabled)
                .orElse(true);
    }

    @Transactional(readOnly = true)
    public List<NotificationSetting> settings(Long me) {
        Set<String> off = preferenceRepository.findByIdAccountId(me).stream()
                .filter(p -> !p.isEnabled()).map(p -> p.getId().getType()).collect(Collectors.toSet());
        return CONFIGURABLE.stream().map(t -> new NotificationSetting(t, !off.contains(t.name()))).toList();
    }

    @Transactional
    public List<NotificationSetting> updateSettings(Long me, List<NotificationSetting> changes) {
        if (changes != null) {
            for (NotificationSetting s : changes) {
                if (s == null || s.type() == null || !CONFIGURABLE.contains(s.type())) continue;
                NotificationPreference.Id id = new NotificationPreference.Id(me, s.type().name());
                preferenceRepository.findById(id).ifPresentOrElse(
                        p -> p.setEnabled(s.enabled()),
                        () -> preferenceRepository.save(new NotificationPreference(me, s.type(), s.enabled())));
            }
        }
        return settings(me);
    }

    // ---------- read side ----------

    @Transactional(readOnly = true)
    public CursorPage<NotificationResponse> list(Long me, Long before, int size) {
        List<Long> excluded = excludedActors(me);
        Pageable limit = PageRequest.of(0, size + 1);
        List<Notification> rows = (before == null)
                ? notificationRepository.findVisibleByIdDesc(me, excluded, limit)
                : notificationRepository.findVisibleBefore(me, before, excluded, limit);
        boolean more = rows.size() > size;
        if (more) rows = rows.subList(0, size);

        Map<Long, UserCard> actors = userCards.load(rows.stream().map(Notification::getActorId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        // A liked comment opens its post
        Map<Long, Long> commentPosts = commentRepository.findAllById(rows.stream()
                        .filter(n -> "COMMENT".equals(n.getTargetType()) && n.getTargetId() != null)
                        .map(Notification::getTargetId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Comment::getId, Comment::getPostId));

        List<NotificationResponse> items = rows.stream()
                .map(n -> new NotificationResponse(n.getId(), n.getType().name(), n.getTargetType(),
                        n.getTargetId(), n.getContent(), n.isRead(), n.getCreatedAt(),
                        n.getActorId() == null ? null : actorCard(actors, n.getActorId()),
                        n.getActorCount(),
                        "POST".equals(n.getTargetType()) ? n.getTargetId()
                                : "COMMENT".equals(n.getTargetType()) ? commentPosts.get(n.getTargetId()) : null))
                .toList();
        return new CursorPage<>(items, more ? rows.get(rows.size() - 1).getId() : null);
    }

    /** The content has no name in it, so a locked actor still needs a placeholder to read as a sentence. */
    private UserCard actorCard(Map<Long, UserCard> actors, Long actorId) {
        return actors.getOrDefault(actorId, new UserCard(actorId, "Người dùng", null));
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long me) {
        return notificationRepository.countVisibleUnread(me, excludedActors(me));
    }

    @Transactional
    public void markRead(Long me, Long id) {
        notificationRepository.findByIdAndRecipientId(id, me).ifPresent(n -> {
            if (!n.isRead()) {
                n.setRead(true);
                publisher.publish(List.of(me), RealtimeEvent.notification());
            }
        });
    }

    @Transactional
    public void markAllRead(Long me) {
        if (notificationRepository.markAllRead(me) > 0) {
            publisher.publish(List.of(me), RealtimeEvent.notification());
        }
    }

    private List<Long> excludedActors(Long me) {
        List<Long> blocked = blockRepository.findIdsBlockedWith(me);
        return blocked.isEmpty() ? List.of(-1L) : blocked;
    }
}
