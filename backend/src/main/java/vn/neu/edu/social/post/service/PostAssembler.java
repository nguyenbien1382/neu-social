package vn.neu.edu.social.post.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.dto.GroupRef;
import vn.neu.edu.social.group.entity.GroupRole;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.interaction.repository.PostLikeRepository;
import vn.neu.edu.social.interaction.repository.SavedPostRepository;
import vn.neu.edu.social.post.dto.AttachmentItem;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.dto.TagItem;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.entity.Tag;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.profile.dto.LookupItem;
import vn.neu.edu.social.profile.entity.Course;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PostAssembler {

    private final UserCardMapper userCards;
    private final FileStorageService fileStorageService;
    private final PostRepository postRepository;
    private final PostLikeRepository likeRepository;
    private final SavedPostRepository savedPostRepository;
    private final CommentRepository commentRepository;
    private final PostAccessPolicy accessPolicy;
    private final StudyGroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;

    public PostResponse toResponse(Post post, AuthUser viewer) {
        return toResponses(List.of(post), viewer).get(0);
    }

    public List<PostResponse> toResponses(List<Post> posts, AuthUser viewer) {
        if (posts.isEmpty()) return List.of();
        List<Long> ids = posts.stream().map(Post::getId).toList();

        // Originals of SHARE posts, kept only if this viewer may still see them (decision 8)
        Set<Long> originalIds = posts.stream().map(Post::getOriginalPostId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Post> originals = postRepository.findAllById(originalIds).stream()
                .filter(o -> accessPolicy.canView(viewer, o))
                .collect(Collectors.toMap(Post::getId, o -> o));

        Set<Long> authorIds = new HashSet<>();
        posts.forEach(p -> authorIds.add(p.getAuthorId()));
        originals.values().forEach(o -> authorIds.add(o.getAuthorId()));
        Map<Long, UserCard> authors = userCards.load(authorIds);

        // Groups of the posts (and of the originals) and their owners, for the "in group X" label and canDelete
        Set<Long> groupIds = new HashSet<>();
        posts.forEach(p -> { if (p.getGroupId() != null) groupIds.add(p.getGroupId()); });
        originals.values().forEach(o -> { if (o.getGroupId() != null) groupIds.add(o.getGroupId()); });

        Map<Long, GroupRef> groups = groupIds.isEmpty() ? Map.of()
                : groupRepository.findAllById(groupIds).stream()
                        .collect(Collectors.toMap(StudyGroup::getId,
                                g -> new GroupRef(g.getId(), g.getName(), g.getPrivacy().name(),
                                        g.getAvatarUrl())));
        Map<Long, Long> groupOwners = groupIds.isEmpty() ? Map.of()
                : memberRepository.findByIdGroupIdInAndRole(groupIds, GroupRole.OWNER).stream()
                        .collect(Collectors.toMap(m -> m.getId().getGroupId(), m -> m.getId().getAccountId()));

        // One grouped query each, for the whole page
        Map<Long, Long> likes = toMap(likeRepository.countByPostIds(ids));
        Map<Long, Long> comments = toMap(commentRepository.countByPostIds(ids, CommentStatus.VISIBLE));
        Map<Long, Long> shares = toMap(postRepository.countSharesByPostIds(ids, PostStatus.VISIBLE));
        Set<Long> liked = new HashSet<>(likeRepository.findLikedPostIds(viewer.id(), ids));
        Set<Long> saved = new HashSet<>(savedPostRepository.findSavedPostIds(viewer.id(), ids));

        return posts.stream().map(p -> {
            Post original = p.getOriginalPostId() == null ? null : originals.get(p.getOriginalPostId());
            PostResponse originalResponse = original == null ? null
                    : build(original, authors, groups, groupOwners, viewer, 0, 0, 0, false, false, false, null);
            boolean shareable = (p.getPostType() == PostType.SHARE)
                    ? original != null && accessPolicy.isShareable(original)
                    : accessPolicy.isShareable(p);
            return build(p, authors, groups, groupOwners, viewer,
                    likes.getOrDefault(p.getId(), 0L),
                    comments.getOrDefault(p.getId(), 0L),
                    shares.getOrDefault(p.getId(), 0L),
                    liked.contains(p.getId()), saved.contains(p.getId()), shareable, originalResponse);
        }).toList();
    }

    private PostResponse build(Post p, Map<Long, UserCard> authors,
                               Map<Long, GroupRef> groups, Map<Long, Long> groupOwners, AuthUser viewer,
                               long likeCount, long commentCount, long shareCount,
                               boolean likedByMe, boolean savedByMe, boolean shareable, PostResponse original) {
        // Anonymous: never put the real author (or their id) in the response, not even for the author
        // (`mine` already tells them it is theirs). A missing card is only possible for an admin
        // looking at a locked author's post.
        UserCard author = p.isAnonymous() ? UserCard.ANONYMOUS
                : authors.getOrDefault(p.getAuthorId(), new UserCard(p.getAuthorId(), "Người dùng", null));
        Course c = p.getCourse();
        GroupRef group = p.getGroupId() == null ? null : groups.get(p.getGroupId());
        boolean mine = p.getAuthorId().equals(viewer.id());
        boolean canDelete = mine
                || (p.getGroupId() != null && viewer.id().equals(groupOwners.get(p.getGroupId())));
        return new PostResponse(
                p.getId(), author, p.getPostType().name(), p.getContent(),
                p.getVisibility().name(), p.getStatus().name(),
                c == null ? null : new LookupItem(c.getId(), c.getCode(), c.getName()),
                p.getTags().stream().sorted(Comparator.comparing(Tag::getName))
                        .map(t -> new TagItem(t.getId(), t.getName())).toList(),
                p.getAttachments().stream()
                        .map(f -> new AttachmentItem(f.getId(), f.getFileType().name(), f.getOriginalName(),
                                f.getSize(), fileStorageService.publicUrl(f)))
                        .toList(),
                group, p.getCreatedAt(), p.getUpdatedAt(), mine, canDelete, p.isAnonymous(),
                likeCount, commentCount, shareCount, likedByMe, savedByMe, shareable, original);
    }

    private Map<Long, Long> toMap(List<IdCount> rows) {
        return rows.stream().collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
    }
}
