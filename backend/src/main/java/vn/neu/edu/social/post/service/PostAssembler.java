package vn.neu.edu.social.post.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.dto.GroupRef;
import vn.neu.edu.social.group.entity.GroupMember;
import vn.neu.edu.social.group.entity.MemberStatus;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.GroupMemberRepository;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.interaction.entity.Comment;
import vn.neu.edu.social.interaction.entity.CommentStatus;
import vn.neu.edu.social.interaction.repository.CommentRepository;
import vn.neu.edu.social.interaction.repository.PostLikeRepository;
import vn.neu.edu.social.interaction.repository.SavedPostRepository;
import vn.neu.edu.social.post.dto.AttachmentItem;
import vn.neu.edu.social.post.dto.PollResponse;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.dto.TagItem;
import vn.neu.edu.social.post.entity.Poll;
import vn.neu.edu.social.post.entity.PollOption;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.entity.PostType;
import vn.neu.edu.social.post.entity.Tag;
import vn.neu.edu.social.post.repository.PollRepository;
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
    private final PollRepository pollRepository;

    public PostResponse toResponse(Post post, AuthUser viewer) {
        return toResponses(List.of(post), viewer).get(0);
    }

    /** What every post on the page needs, loaded with one grouped query each. */
    private record Context(AuthUser viewer, Map<Long, UserCard> authors, Map<Long, GroupRef> groups,
                           Set<Long> moderatedGroups, Set<Long> visibleAnswers, Map<Long, PollResponse> polls) {}

    public List<PostResponse> toResponses(List<Post> posts, AuthUser viewer) {
        if (posts.isEmpty()) return List.of();
        List<Long> ids = posts.stream().map(Post::getId).toList();

        // Originals of SHARE posts, batch-checked in one SQL query instead of N*canView queries
        Set<Long> originalIds = posts.stream().map(Post::getOriginalPostId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Post> originals;
        if (originalIds.isEmpty()) {
            originals = Map.of();
        } else if (viewer.role() == AccountRole.ADMIN) {
            originals = postRepository.findAllById(originalIds).stream()
                    .filter(o -> accessPolicy.canView(viewer, o))
                    .collect(Collectors.toMap(Post::getId, o -> o));
        } else {
            originals = postRepository.findViewableByIds(viewer.id(), originalIds).stream()
                    .collect(Collectors.toMap(Post::getId, o -> o));
        }

        List<Post> all = new java.util.ArrayList<>(posts);
        all.addAll(originals.values());

        Map<Long, UserCard> authors = userCards.load(all.stream().map(Post::getAuthorId).collect(Collectors.toSet()));

        // Groups of the posts (and of the originals), for the "in group X" label, and the ones the viewer moderates
        Set<Long> groupIds = all.stream().map(Post::getGroupId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, StudyGroup> groupEntities = groupIds.isEmpty() ? Map.of()
                : groupRepository.findAllById(groupIds).stream()
                        .collect(Collectors.toMap(StudyGroup::getId, g -> g));
        Map<Long, GroupRef> groups = groupEntities.values().stream()
                .collect(Collectors.toMap(StudyGroup::getId,
                        g -> new GroupRef(g.getId(), g.getName(), g.getPrivacy().name(), g.getAvatarUrl())));
        Set<Long> moderated = groupIds.isEmpty() ? Set.of()
                : memberRepository.findByIdAccountIdAndIdGroupIdIn(viewer.id(), groupIds).stream()
                        .filter(m -> m.getStatus() == MemberStatus.JOINED && m.getRole().canModerate())
                        .map(m -> m.getId().getGroupId())
                        .filter(gid -> groupEntities.containsKey(gid)
                                && groupEntities.get(gid).getStatus() == vn.neu.edu.social.group.entity.GroupStatus.ACTIVE)
                        .collect(Collectors.toSet());

        // Chosen answers count only while the comment is VISIBLE and authored by an ACTIVE account
        Set<Long> answerIds = all.stream().map(Post::getAcceptedCommentId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> visibleAnswers = answerIds.isEmpty() ? Set.of()
                : new HashSet<>(commentRepository.findActiveVisibleIds(answerIds, CommentStatus.VISIBLE));

        Context ctx = new Context(viewer, authors, groups, moderated, visibleAnswers,
                polls(all.stream().map(Post::getId).toList(), viewer));

        // Counters for the page's own posts
        Map<Long, Long> likes = toMap(likeRepository.countByPostIds(ids));
        Map<Long, Long> comments = toMap(commentRepository.countByPostIds(ids, CommentStatus.VISIBLE));
        Map<Long, Long> shares = toMap(postRepository.countSharesByPostIds(ids, PostStatus.VISIBLE));
        Set<Long> liked = new HashSet<>(likeRepository.findLikedPostIds(viewer.id(), ids));
        Set<Long> saved = new HashSet<>(savedPostRepository.findSavedPostIds(viewer.id(), ids));

        return posts.stream().map(p -> {
            Post original = p.getOriginalPostId() == null ? null : originals.get(p.getOriginalPostId());
            PostResponse originalResponse = original == null ? null
                    : build(original, ctx, 0, 0, 0, false, false, false, null);
            boolean shareable = p.getStatus() == PostStatus.VISIBLE && ((p.getPostType() == PostType.SHARE)
                    ? original != null && accessPolicy.isShareable(original)
                    : accessPolicy.isShareable(p));
            return build(p, ctx,
                    likes.getOrDefault(p.getId(), 0L),
                    comments.getOrDefault(p.getId(), 0L),
                    shares.getOrDefault(p.getId(), 0L),
                    liked.contains(p.getId()), saved.contains(p.getId()), shareable, originalResponse);
        }).toList();
    }

    private PostResponse build(Post p, Context ctx, long likeCount, long commentCount, long shareCount,
                               boolean likedByMe, boolean savedByMe, boolean shareable, PostResponse original) {
        AuthUser viewer = ctx.viewer();
        // Anonymous: never put the real author (or their id) in the response, not even for the author
        // (`mine` already tells them it is theirs). A missing card is only possible for an admin
        // looking at a locked author's post.
        UserCard author = p.isAnonymous() ? UserCard.ANONYMOUS
                : ctx.authors().getOrDefault(p.getAuthorId(), new UserCard(p.getAuthorId(), "Người dùng", null));
        Course c = p.getCourse();
        GroupRef group = p.getGroupId() == null ? null : ctx.groups().get(p.getGroupId());
        boolean mine = p.getAuthorId().equals(viewer.id());
        boolean moderator = p.getGroupId() != null && ctx.moderatedGroups().contains(p.getGroupId());
        boolean canDelete = viewer.role() == AccountRole.ADMIN
                || ((mine || moderator) && p.getStatus() == PostStatus.VISIBLE);
        Long answer = p.getAcceptedCommentId() != null && ctx.visibleAnswers().contains(p.getAcceptedCommentId())
                ? p.getAcceptedCommentId() : null;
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
                likeCount, commentCount, shareCount, likedByMe, savedByMe, shareable, original,
                answer,
                p.getGroupId() != null && p.getPinnedAt() != null,
                moderator && p.getStatus() == PostStatus.VISIBLE,
                ctx.polls().get(p.getId()));
    }

    /** Polls of these posts, keyed by post id, with the counts and this viewer's choices. */
    private Map<Long, PollResponse> polls(List<Long> postIds, AuthUser viewer) {
        List<Poll> polls = pollRepository.findByPostIdIn(postIds);
        if (polls.isEmpty()) return Map.of();
        List<Long> pollIds = polls.stream().map(Poll::getId).toList();

        Map<Long, List<PollOption>> options = pollRepository.findOptions(pollIds).stream()
                .collect(Collectors.groupingBy(PollOption::getPollId));
        Map<Long, Long> votes = toMap(pollRepository.countVotesByOption(pollIds));
        Map<Long, Long> voters = toMap(pollRepository.countVoters(pollIds));
        Set<Long> mine = new HashSet<>(pollRepository.findMyOptionIds(pollIds, viewer.id()));

        return polls.stream().collect(Collectors.toMap(Poll::getPostId, poll -> {
            List<PollResponse.Option> items = options.getOrDefault(poll.getId(), List.of()).stream()
                    .map(o -> new PollResponse.Option(o.getId(), o.getText(),
                            votes.getOrDefault(o.getId(), 0L), mine.contains(o.getId())))
                    .toList();
            return new PollResponse(poll.getId(), poll.isMultipleChoice(), poll.getClosesAt(), poll.isClosed(),
                    voters.getOrDefault(poll.getId(), 0L),
                    items.stream().anyMatch(PollResponse.Option::votedByMe), items);
        }));
    }

    private Map<Long, Long> toMap(List<IdCount> rows) {
        return rows.stream().collect(Collectors.toMap(IdCount::getId, IdCount::getTotal));
    }
}
