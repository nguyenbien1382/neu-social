package vn.neu.edu.social.interaction.dto;

import vn.neu.edu.social.post.dto.AttachmentItem;
import vn.neu.edu.social.social.dto.UserCard;

import java.time.LocalDateTime;

public record CommentResponse(
        Long id,
        Long postId,
        Long parentId,
        UserCard author,                         // the "Ẩn danh" placeholder when anonymous
        boolean anonymous,
        String content,                          // null for an image-only comment; may hold @[Name](id) mentions
        AttachmentItem image,                    // null = no image
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        long replyCount,                         // level-1 and level-2 comments (always 0 at level 3)
        boolean canEdit,                         // I wrote it
        boolean canDelete,                       // I wrote it, I own the post, moderate its group, or I'm an admin
        long likeCount,
        boolean likedByMe,
        boolean accepted,                        // chosen as the best answer to the question
        boolean canAccept) {}                    // I asked the question and this is someone else's comment
