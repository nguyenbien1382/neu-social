package vn.neu.edu.social.notification.entity;

public enum NotificationType {
    FRIEND_REQUEST, FRIEND_ACCEPTED, FOLLOW, LIKE, COMMENT, REPLY, SHARE, MESSAGE, GROUP, REPORT_RESULT, WARNING,
    MENTION,            // someone wrote @you in a post or comment
    ANSWER_ACCEPTED     // the author of a question chose your comment as the best answer
}
