package vn.neu.edu.social.notification.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.notification.dto.NotificationSetting;
import vn.neu.edu.social.notification.entity.Notification;
import vn.neu.edu.social.notification.entity.NotificationType;
import vn.neu.edu.social.notification.repository.NotificationActorRepository;
import vn.neu.edu.social.notification.repository.NotificationPreferenceRepository;
import vn.neu.edu.social.notification.repository.NotificationRepository;
import vn.neu.edu.social.social.repository.BlockRepository;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository notificationRepository;
    @Mock NotificationActorRepository actorRepository;
    @Mock NotificationPreferenceRepository preferenceRepository;
    @Mock CommentRepository commentRepository;
    @Mock BlockRepository blockRepository;
    @Mock RealtimePublisher publisher;
    @Mock UserCardMapper userCards;
    @InjectMocks NotificationService service;

    @Test
    void follow_groupsIntoExistingUnreadFollowNotificationInPlace() {
        Notification existing = new Notification();
        existing.setId(100L);
        existing.setRecipientId(1L);
        existing.setActorId(2L);
        existing.setType(NotificationType.FOLLOW);
        existing.setTargetType("USER");
        existing.setTargetId(2L);
        existing.setActorCount(1);

        when(preferenceRepository.findById(any())).thenReturn(Optional.empty());
        when(notificationRepository.findFirstByRecipientIdAndTypeAndReadFalseAndActorIdIsNotNullOrderByIdDesc(
                1L, NotificationType.FOLLOW)).thenReturn(Optional.of(existing));
        when(actorRepository.insertIgnore(100L, 2L)).thenReturn(0);
        when(actorRepository.insertIgnore(100L, 3L)).thenReturn(1);

        service.notify(1L, 3L, NotificationType.FOLLOW, "USER", 3L, "đã bắt đầu theo dõi bạn");

        assertEquals(2, existing.getActorCount());
        assertEquals(3L, existing.getActorId());
        assertEquals(3L, existing.getTargetId());
        verify(notificationRepository, never()).delete(any());
        verify(notificationRepository, never()).save(any());
        verify(publisher).publish(eq(List.of(1L)), any());
    }

    @Test
    void updateSettings_ignoresNullEntriesSafely() {
        when(preferenceRepository.findByIdAccountId(1L)).thenReturn(List.of());

        List<NotificationSetting> result = service.updateSettings(1L,
                Arrays.asList(null, new NotificationSetting(null, false)));

        assertEquals(NotificationService.CONFIGURABLE.size(), result.size());
    }

    @Test
    void notify_skipsWhenActorAndRecipientAreBlocked() {
        when(blockRepository.existsEitherWay(1L, 2L)).thenReturn(true);

        service.notify(1L, 2L, NotificationType.GROUP, "GROUP", 10L, "đã thêm hạn chót");

        verify(notificationRepository, never()).save(any());
        verify(publisher, never()).publish(any(), any());
    }

    @Test
    void markRead_usesAtomicUpdateAndPublishesOnlyWhenChanged() {
        when(notificationRepository.markRead(50L, 1L)).thenReturn(1);

        service.markRead(1L, 50L);

        verify(notificationRepository).markRead(50L, 1L);
        verify(publisher).publish(eq(List.of(1L)), any());
    }
}
