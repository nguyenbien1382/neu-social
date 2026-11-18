package vn.neu.edu.social.notification.dto;

import jakarta.validation.constraints.NotNull;
import vn.neu.edu.social.notification.entity.NotificationType;

/** One line of the notification settings: a type and whether the user receives it. */
public record NotificationSetting(@NotNull NotificationType type, boolean enabled) {}
