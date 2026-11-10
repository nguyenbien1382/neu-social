package vn.neu.edu.social.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.common.CursorPage;
import vn.neu.edu.social.common.realtime.RealtimeEvent;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.notification.dto.NotificationResponse;
import vn.neu.edu.social.notification.entity.Notification;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.repository.NotificationRepository;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.ProfileRepository;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ProfileRepository profileRepository;
    private final RealtimePublisher publisher;
    private final UserCardMapper userCards;

    /**
     * Saves a notification and pushes it live. The content starts with the actor's name, e.g.
     * "Nguyễn Văn A đã gửi cho bạn lời mời kết bạn".
     */
    public void notify(Long recipientId, Long actorId, NotificationType type,
                       String targetType, Long targetId, String action) {
        if (actorId != null && actorId.equals(recipientId)) {
            return;                               // never notify yourself
        }
        String content = action;
        if (actorId != null) {
            String name = profileRepository.findById(actorId).map(Profile::getFullName).orElse("Ai đó");
            content = name + " " + action;
        }

        Notification n = new Notification();
        n.setRecipientId(recipientId);
        n.setActorId(actorId);
        n.setType(type);
        n.setTargetType(targetType);
        n.setTargetId(targetId);
        n.setContent(content.length() > 500 ? content.substring(0, 500) : content);
        notificationRepository.save(n);
        publisher.publish(List.of(recipientId), RealtimeEvent.notification());
    }

    /** Undo a notification, e.g. when a like is removed. */
    public void remove(Long recipientId, Long actorId, NotificationType type, String targetType, Long targetId) {
        notificationRepository.deleteByRecipientIdAndActorIdAndTypeAndTargetTypeAndTargetId(
                recipientId, actorId, type, targetType, targetId);
    }

    public void removeFriendRequest(Long recipientId, Long actorId) {
        notificationRepository.deleteByRecipientIdAndActorIdAndType(
                recipientId, actorId, NotificationType.FRIEND_REQUEST);
    }

    // ---------- read side ----------

    @Transactional(readOnly = true)
    public CursorPage<NotificationResponse> list(Long me, Long before, int size) {
        Pageable limit = PageRequest.of(0, size + 1);
        List<Notification> rows = (before == null)
                ? notificationRepository.findByRecipientIdOrderByIdDesc(me, limit)
                : notificationRepository.findByRecipientIdAndIdLessThanOrderByIdDesc(me, before, limit);
        boolean more = rows.size() > size;
        if (more) rows = rows.subList(0, size);

        Map<Long, UserCard> actors = userCards.load(rows.stream().map(Notification::getActorId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        List<NotificationResponse> items = rows.stream()
                .map(n -> new NotificationResponse(n.getId(), n.getType().name(), n.getTargetType(),
                        n.getTargetId(), n.getContent(), n.isRead(), n.getCreatedAt(),
                        n.getActorId() == null ? null : actors.get(n.getActorId())))
                .toList();
        return new CursorPage<>(items, more ? rows.get(rows.size() - 1).getId() : null);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long me) {
        return notificationRepository.countByRecipientIdAndReadFalse(me);
    }

    @Transactional
    public void markRead(Long me, Long id) {
        notificationRepository.findByIdAndRecipientId(id, me).ifPresent(n -> n.setRead(true));
    }

    @Transactional
    public void markAllRead(Long me) {
        notificationRepository.markAllRead(me);
    }
}
