package vn.neu.edu.social.report.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.chat.entity.Message;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.TextEntities;
import vn.neu.edu.social.profile.repository.ProfileRepository;
import vn.neu.edu.social.report.dto.ReportTarget;
import vn.neu.edu.social.report.entity.ReportTargetType;

import java.util.List;
import java.util.Optional;

/**
 * Every report points at one of five kinds of thing. This turns (type, id) into what the rest of
 * the phase needs: who is responsible, what to show the admin, and where to link.
 */
@Component
@RequiredArgsConstructor
public class ReportTargetResolver {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final StudyGroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final ProfileRepository profileRepository;
    private final MessageRepository messageRepository;

    @Transactional(readOnly = true)
    public Optional<ReportTarget> resolve(ReportTargetType type, Long id) {
        return switch (type) {
            case POST -> postRepository.findById(id).map(p -> new ReportTarget(type, id,
                    p.getAuthorId(), cut(p.getContent(), "[Bài viết không có nội dung văn bản]"),
                    p.getStatus().name(), id));

            case COMMENT -> commentRepository.findById(id).map(c -> new ReportTarget(type, id,
                    c.getAuthorId(), cut(c.getContent(), ""), c.getStatus().name(), c.getPostId()));

            case GROUP -> groupRepository.findById(id).map(g -> new ReportTarget(type, id,
                    ownerOf(g), g.getName(), g.getStatus().name(), id));

            case USER -> profileRepository.findById(id).map(p -> new ReportTarget(type, id,
                    id, p.getFullName(), p.getAccount().getStatus().name(), id));

            case MESSAGE -> messageRepository.findById(id).map(m -> new ReportTarget(type, id,
                    m.getSenderId(), cut(messageText(m), ""), m.isHidden() ? "HIDDEN" : "SENT", null));
        };
    }

    /** The current owner comes from group_members; created_by is only the original creator. */
    private Long ownerOf(StudyGroup g) {
        return groupMemberRepository.findByIdGroupIdInAndRole(List.of(g.getId()), GroupRole.OWNER).stream()
                .map(m -> m.getId().getAccountId()).findFirst().orElse(g.getCreatedBy());
    }

    private String messageText(Message m) {
        return switch (m.getMessageType()) {
            case TEXT -> m.getContent();
            case FILE -> "[Tệp đính kèm]";
            case POST -> "[Bài viết được chia sẻ]";
        };
    }

    private String cut(String text, String fallback) {
        if (text == null || text.isBlank()) return fallback;
        text = TextEntities.plain(text);                // "@[Tên](12)" -> "@Tên"
        return text.length() > 500 ? text.substring(0, 500) + "…" : text;
    }
}
