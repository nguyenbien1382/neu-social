package vn.neu.edu.social.search.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.file.entity.StoredFile;
import vn.neu.edu.social.file.repository.StoredFileRepository;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.group.dto.GroupRef;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.group.entity.StudyGroup;
import vn.neu.edu.social.group.repository.StudyGroupRepository;
import vn.neu.edu.social.group.service.GroupAssembler;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAssembler;
import vn.neu.edu.social.search.dto.DocumentSearchItem;
import vn.neu.edu.social.search.dto.SearchOverview;
import vn.neu.edu.social.search.dto.SearchTerm;
import vn.neu.edu.social.search.dto.SuggestResponse;
import vn.neu.edu.social.search.dto.UserSearchItem;
import vn.neu.edu.social.search.repository.DocumentHit;
import vn.neu.edu.social.search.repository.SearchQueryRepository;
import vn.neu.edu.social.search.repository.UserHit;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SearchService {

    private static final long NONE = -1;                                    // decision 5
    private static final int MAX_PAGE = 100;
    private static final int MAX_DAYS = 3650;
    private static final LocalDateTime EPOCH = LocalDateTime.of(2000, 1, 1, 0, 0);

    private final SearchQueryRepository queries;
    private final UserCardMapper userCards;
    private final PostRepository postRepository;
    private final PostAssembler postAssembler;
    private final StudyGroupRepository groupRepository;
    private final GroupAssembler groupAssembler;
    private final StoredFileRepository fileRepository;
    private final FileStorageService fileStorageService;

    // ---------- UC07: suggestions while typing ----------

    public SuggestResponse suggest(AuthUser me, String q) {
        SearchTerm t = SearchTerm.of(q);
        if (t.tooShort()) return new SuggestResponse(List.of(), List.of(), List.of());

        List<String> keywords = queries.suggestKeywords(me.id(), t.contains());
        List<Long> userIds = queries.suggestUsers(me.id(), t.text(), t.contains(), t.prefix(), NONE, -1, 5);
        Map<Long, UserCard> userMap = userCards.load(userIds);
        List<UserCard> users = userIds.stream().map(userMap::get).filter(Objects::nonNull).toList();

        List<Long> groupIds = queries.suggestGroups(me.id(), t.text(), t.contains(), t.prefix(),
                NONE, NONE, -1, 5);
        List<GroupRef> groups = inOrder(groupIds, groupRepository.findAllById(groupIds), StudyGroup::getId)
                .stream()
                .map(g -> new GroupRef(g.getId(), g.getName(), g.getPrivacy().name(), g.getAvatarUrl()))
                .toList();

        return new SuggestResponse(keywords, users, groups);
    }

    // ---------- UC07: the first few results of every type ----------

    public SearchOverview overview(AuthUser me, String q) {
        return new SearchOverview(
                users(me, q, null, null, 0, 5),
                posts(me, q, null, null, null, 0, 3),
                documents(me, q, null, null, 0, 5),
                groups(me, q, null, null, null, 0, 4));
    }

    // ---------- one type, with filters ----------

    public PageResponse<UserSearchItem> users(AuthUser me, String q, Long majorId, Integer cohort,
                                              int page, int size) {
        int safePage = clampPage(page);
        long safeMajor = orNone(majorId);
        int safeCohort = cohortOrNone(cohort);
        SearchTerm t = SearchTerm.of(q);
        if (t.tooShort()) return pageOf(List.of(), 0, safePage, size);

        List<UserHit> hits = queries.searchUsers(me.id(), t.text(), t.contains(), t.prefix(),
                safeMajor, safeCohort, size, safePage * size);
        Map<Long, UserCard> cards = userCards.load(hits.stream().map(UserHit::getId).toList());
        List<UserSearchItem> items = hits.stream()
                .filter(h -> cards.containsKey(h.getId()))
                .map(h -> new UserSearchItem(cards.get(h.getId()), Boolean.TRUE.equals(h.getFriend())))
                .toList();
        long total = hits.isEmpty()
                ? (safePage > 0 ? queries.countUsers(me.id(), t.text(), t.contains(), safeMajor, safeCohort) : 0)
                : hits.get(0).getTotal();
        return pageOf(items, total, safePage, size);
    }

    public PageResponse<PostResponse> posts(AuthUser me, String q, Long courseId, Long tagId,
                                            Integer days, int page, int size) {
        int safePage = clampPage(page);
        long safeCourse = orNone(courseId);
        long safeTag = orNone(tagId);
        SearchTerm t = SearchTerm.of(q);
        if (t.tooShort()) return pageOf(List.of(), 0, safePage, size);

        LocalDateTime since = since(days);
        List<IdCount> hits = queries.searchPosts(me.id(), t.contains(), safeCourse, safeTag,
                since, size, safePage * size);
        List<Long> ids = hits.stream().map(IdCount::getId).toList();
        List<Post> posts = inOrder(ids, postRepository.findAllById(ids), Post::getId);
        long total = hits.isEmpty()
                ? (safePage > 0 ? queries.countPosts(me.id(), t.contains(), safeCourse, safeTag, since) : 0)
                : hits.get(0).getTotal();
        return pageOf(postAssembler.toResponses(posts, me), total, safePage, size);
    }

    public PageResponse<DocumentSearchItem> documents(AuthUser me, String q, Long courseId,
                                                      Integer days, int page, int size) {
        int safePage = clampPage(page);
        long safeCourse = orNone(courseId);
        SearchTerm t = SearchTerm.of(q);
        if (t.tooShort()) return pageOf(List.of(), 0, safePage, size);

        LocalDateTime since = since(days);
        List<DocumentHit> hits = queries.searchDocuments(me.id(), t.contains(), safeCourse,
                since, size, safePage * size);
        long total = hits.isEmpty()
                ? (safePage > 0 ? queries.countDocuments(me.id(), t.contains(), safeCourse, since) : 0)
                : hits.get(0).getTotal();
        return documentPage(hits, total, safePage, size);
    }

    /**
     * The document library of one course: every file attached to a post about it that the viewer may
     * see, optionally filtered by name (q may be blank). A 1-character q returns empty instead of all docs.
     */
    public PageResponse<DocumentSearchItem> courseDocuments(AuthUser me, Long courseId, String q, int page, int size) {
        int safePage = clampPage(page);
        String pattern;
        if (q == null || q.isBlank()) {
            pattern = "%";
        } else {
            SearchTerm t = SearchTerm.of(q);
            if (t.tooShort()) return pageOf(List.of(), 0, safePage, size);
            pattern = t.contains();
        }
        List<DocumentHit> hits = queries.searchDocuments(me.id(), pattern, courseId, EPOCH, size, safePage * size);
        long total = hits.isEmpty()
                ? (safePage > 0 ? queries.countDocuments(me.id(), pattern, courseId, EPOCH) : 0)
                : hits.get(0).getTotal();
        return documentPage(hits, total, safePage, size);
    }

    private PageResponse<DocumentSearchItem> documentPage(List<DocumentHit> hits, long total, int page, int size) {
        Map<Long, StoredFile> files = fileRepository
                .findAllById(hits.stream().map(DocumentHit::getFileId).toList()).stream()
                .collect(Collectors.toMap(StoredFile::getId, f -> f));
        Map<Long, Post> posts = postRepository
                .findAllById(hits.stream().map(DocumentHit::getPostId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Post::getId, p -> p));
        // Anonymous posts never expose their author, same as PostAssembler
        Map<Long, UserCard> cards = userCards.load(posts.values().stream()
                .filter(p -> !p.isAnonymous()).map(Post::getAuthorId).collect(Collectors.toSet()));

        List<DocumentSearchItem> items = hits.stream()
                .filter(h -> files.containsKey(h.getFileId()) && posts.containsKey(h.getPostId()))
                .map(h -> {
                    StoredFile f = files.get(h.getFileId());
                    Post p = posts.get(h.getPostId());
                    UserCard uploader = p.isAnonymous() ? UserCard.ANONYMOUS
                            : cards.getOrDefault(p.getAuthorId(),
                                    new UserCard(p.getAuthorId(), "Người dùng", null));
                    return new DocumentSearchItem(f.getId(), f.getOriginalName(), f.getSize(),
                            fileStorageService.publicUrl(f), p.getId(), uploader, p.getCreatedAt());
                })
                .toList();
        return pageOf(items, total, page, size);
    }

    public PageResponse<GroupResponse> groups(AuthUser me, String q, Long courseId, Long majorId,
                                              Integer cohort, int page, int size) {
        int safePage = clampPage(page);
        long safeCourse = orNone(courseId);
        long safeMajor = orNone(majorId);
        int safeCohort = cohortOrNone(cohort);
        SearchTerm t = SearchTerm.of(q);
        if (t.tooShort()) return pageOf(List.of(), 0, safePage, size);

        List<IdCount> hits = queries.searchGroups(me.id(), t.text(), t.contains(), t.prefix(),
                safeCourse, safeMajor, safeCohort, size, safePage * size);
        List<Long> ids = hits.stream().map(IdCount::getId).toList();
        List<StudyGroup> groups = inOrder(ids, groupRepository.findAllById(ids), StudyGroup::getId);
        long total = hits.isEmpty()
                ? (safePage > 0 ? queries.countGroups(me.id(), t.contains(), safeCourse, safeMajor, safeCohort) : 0)
                : hits.get(0).getTotal();
        return pageOf(groupAssembler.toResponses(groups, me), total, safePage, size);
    }

    // ---------- helpers ----------

    private int clampPage(int page) {
        return Math.min(Math.max(page, 0), MAX_PAGE);
    }

    private long orNone(Long id) {
        if (id == null) return NONE;
        if (id <= 0) throw new AppException(HttpStatus.BAD_REQUEST, "Tham số lọc không hợp lệ");
        return id;
    }

    private int cohortOrNone(Integer cohort) {
        if (cohort == null) return -1;
        if (cohort <= 0) throw new AppException(HttpStatus.BAD_REQUEST, "Khóa không hợp lệ");
        return cohort;
    }

    private LocalDateTime since(Integer days) {
        return (days == null || days <= 0) ? EPOCH : LocalDateTime.now().minusDays(Math.min(days, MAX_DAYS));
    }

    /** findAllById does not keep the order of the ids, so put the rows back in ranked order. */
    private <T> List<T> inOrder(List<Long> ids, List<T> rows, Function<T, Long> idOf) {
        Map<Long, T> byId = rows.stream().collect(Collectors.toMap(idOf, r -> r));
        return ids.stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    private <T> PageResponse<T> pageOf(List<T> items, long total, int page, int size) {
        return new PageResponse<>(items, page, size, total, (long) (page + 1) * size < total);
    }
}
