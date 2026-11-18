package vn.neu.edu.social.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.neu.edu.social.notification.entity.NotificationPreference;

import java.util.List;

public interface NotificationPreferenceRepository
        extends JpaRepository<NotificationPreference, NotificationPreference.Id> {

    List<NotificationPreference> findByIdAccountId(Long accountId);
}
