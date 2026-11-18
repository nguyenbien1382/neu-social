package vn.neu.edu.social.post.dto;

import vn.neu.edu.social.group.dto.GroupRef;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;
import java.util.List;

public record PostResponse(
        Long id,
        UserCard author,
        String postType,
        String content,
        String visibility,
        String status,
        LookupItem course,
        List<TagItem> tags,
        List<AttachmentItem> attachments,
        GroupRef group,                          // null = not posted in a group
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean mine,
        boolean canDelete,                       // author, or owner of the post's group
        boolean anonymous,                       // true: `author` is the "Ẩn danh" placeholder
        long likeCount,
        long commentCount,
        long shareCount,
        boolean likedByMe,
        boolean savedByMe,
        boolean shareable,                       // show the "Chia sẻ" button?
        PostResponse originalPost,               // SHARE only; null = original unavailable
        Long acceptedCommentId,                  // QUESTION only: the chosen answer, null if none (or no longer visible)
        boolean pinned,                          // pinned as an announcement in its group
        boolean canPin,                          // owner or moderator of the post's group
        PollResponse poll) {}                    // null = no poll
