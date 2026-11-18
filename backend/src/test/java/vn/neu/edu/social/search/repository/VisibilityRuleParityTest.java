package vn.neu.edu.social.search.repository;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import vn.neu.edu.social.auth.entity.AccountRole;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.post.entity.Post;
import vn.neu.edu.social.post.entity.PostStatus;
import vn.neu.edu.social.post.repository.PostRepository;
import vn.neu.edu.social.post.service.PostAccessPolicy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * "Who may see this post?" is written three times: PostAccessPolicy.canView (Java), PostRepository's
 * VIEWABLE_BY_ME and feed query, and SearchSql.VISIBLE_POST. This builds a grid of posts covering every
 * case those rules distinguish, then checks, for every user as the viewer, that the SQL versions agree
 * with the Java one. If someone changes one copy and forgets the others, this fails.
 *
 * Runs against a real PostgreSQL in Docker (the queries use Postgres-only SQL); skipped without Docker.
 * It lives in this package only because SearchSql is package-private.
 */
@SpringBootTest(properties = "app.upload-dir=${java.io.tmpdir}/neu-social-test-uploads")
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VisibilityRuleParityTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Autowired JdbcTemplate jdbc;
    @Autowired NamedParameterJdbcTemplate named;
    @Autowired PostRepository postRepository;
    @Autowired PostAccessPolicy accessPolicy;

    /** Every non-admin account of the fixture; each one takes a turn as the viewer. */
    private final List<Long> viewers = new ArrayList<>();
    private final Map<String, Long> users = new HashMap<>();
    private final Map<String, Long> groups = new HashMap<>();

    @BeforeAll
    void buildFixture() {
        // Accounts. "viewer" is the main point of view; the others are named after how they relate to it.
        for (String name : List.of("viewer", "friend", "stranger", "blocksViewer", "blockedByViewer",
                "friendButBlocked", "follower")) {
            users.put(name, account(name, "ACTIVE"));
        }
        users.put("locked", account("locked", "LOCKED"));
        viewers.addAll(users.values());

        friends("viewer", "friend");
        friends("viewer", "friendButBlocked");
        friends("viewer", "locked");
        block("blocksViewer", "viewer");
        block("viewer", "blockedByViewer");
        block("friendButBlocked", "viewer");
        pendingRequest("stranger", "viewer");                       // pending is not a friendship
        jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)",
                users.get("viewer"), users.get("stranger"));        // follows only matter for the feed
        jdbc.update("INSERT INTO follows (follower_id, following_id) VALUES (?, ?)",
                users.get("follower"), users.get("viewer"));

        // Groups: every privacy and status, and every kind of membership of the viewer
        groups.put("publicJoined", group("PUBLIC", "ACTIVE"));
        groups.put("publicNotJoined", group("PUBLIC", "ACTIVE"));
        groups.put("privateJoined", group("PRIVATE", "ACTIVE"));
        groups.put("privateNotJoined", group("PRIVATE", "ACTIVE"));
        groups.put("privatePending", group("PRIVATE", "ACTIVE"));
        groups.put("lockedJoined", group("PUBLIC", "LOCKED"));
        groups.put("deletedJoined", group("PUBLIC", "DELETED"));
        for (String g : List.of("publicJoined", "privateJoined", "lockedJoined", "deletedJoined")) {
            member(g, "viewer", "JOINED");
        }
        member("privatePending", "viewer", "PENDING");
        member("privateNotJoined", "friend", "JOINED");
        member("privateJoined", "stranger", "JOINED");

        // Posts: every author x every place x every status (x anonymous, inside groups)
        for (Long author : users.values()) {
            for (String status : List.of("VISIBLE", "HIDDEN", "DELETED")) {
                for (String visibility : List.of("PUBLIC", "FRIENDS", "ONLY_ME")) {
                    post(author, null, visibility, status, false);
                }
                for (Long group : groups.values()) {
                    post(author, group, "PUBLIC", status, false);
                    post(author, group, "PUBLIC", status, true);
                }
            }
        }
    }

    @Test
    void viewableByMe_matchesCanView() {
        for (Long viewer : viewers) {
            Set<Long> sql = ids("SELECT p.id FROM posts p WHERE " + PostRepository.VIEWABLE_BY_ME, viewer);
            assertEquals(expectedByJava(viewer), sql, "PostRepository.VIEWABLE_BY_ME, viewer " + name(viewer));
        }
    }

    /**
     * Search is canView minus two things on purpose: it never lists HIDDEN posts or posts of a group that
     * is no longer ACTIVE, not even to their author (who can still open them from their own profile).
     */
    @Test
    void searchVisiblePost_matchesCanView_withoutHiddenOrClosedGroups() {
        Map<Long, Post> posts = allPosts();
        Set<Long> activeGroups = Set.copyOf(jdbc.queryForList(
                "SELECT id FROM study_groups WHERE status = 'ACTIVE'", Long.class));
        for (Long viewer : viewers) {
            Set<Long> expected = expectedByJava(viewer).stream()
                    .filter(id -> posts.get(id).getStatus() == PostStatus.VISIBLE)
                    .filter(id -> posts.get(id).getGroupId() == null
                            || activeGroups.contains(posts.get(id).getGroupId()))
                    .collect(Collectors.toCollection(TreeSet::new));
            Set<Long> sql = ids("SELECT p.id FROM posts p " + SearchSql.POST_JOINS
                    + " WHERE " + SearchSql.VISIBLE_POST, viewer);
            assertEquals(expected, sql, "SearchSql.VISIBLE_POST, viewer " + name(viewer));
        }
    }

    /** The feed has its own "whose posts" rule, but must never show a post canView would refuse. */
    @Test
    void feed_neverShowsAPostCanViewRefuses() {
        for (Long viewer : viewers) {
            Set<Long> allowed = expectedByJava(viewer);
            for (boolean includeMine : List.of(true, false)) {
                List<Long> feed = postRepository.findFeed(viewer, includeMine, Long.MAX_VALUE, 10_000)
                        .stream().map(Post::getId).toList();
                assertTrue(allowed.containsAll(feed),
                        "findFeed(includeMine=" + includeMine + ") shows posts canView refuses, viewer " + name(viewer));
            }
        }
        // Sanity: the grid really reaches the feed (friends, follows and joined groups)
        assertFalse(postRepository.findFeed(users.get("viewer"), false, Long.MAX_VALUE, 10_000).isEmpty());
    }

    // ---------- helpers ----------

    private Set<Long> expectedByJava(Long viewer) {
        AuthUser me = new AuthUser(viewer, name(viewer) + "@test.neu.edu.vn", AccountRole.USER);
        return allPosts().values().stream()
                .filter(p -> accessPolicy.canView(me, p))
                .map(Post::getId)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private Map<Long, Post> allPosts() {
        return postRepository.findAll().stream().collect(Collectors.toMap(Post::getId, p -> p));
    }

    private Set<Long> ids(String sql, Long viewer) {
        return new TreeSet<>(named.queryForList(sql, Map.of("me", viewer), Long.class));
    }

    private String name(Long id) {
        return users.entrySet().stream().filter(e -> e.getValue().equals(id))
                .map(Map.Entry::getKey).findFirst().orElse(String.valueOf(id));
    }

    private Long account(String name, String status) {
        Long id = jdbc.queryForObject("""
                INSERT INTO accounts (email, password_hash, role, status) VALUES (?, 'x', 'USER', ?)
                RETURNING id""", Long.class, name + "@test.neu.edu.vn", status);
        jdbc.update("INSERT INTO profiles (account_id, full_name) VALUES (?, ?)", id, name);
        return id;
    }

    private void friends(String a, String b) {
        jdbc.update("""
                INSERT INTO friendships (sender_id, receiver_id, status, accepted_at)
                VALUES (?, ?, 'ACCEPTED', CURRENT_TIMESTAMP)""", users.get(a), users.get(b));
    }

    private void pendingRequest(String from, String to) {
        jdbc.update("INSERT INTO friendships (sender_id, receiver_id) VALUES (?, ?)", users.get(from), users.get(to));
    }

    private void block(String blocker, String blocked) {
        jdbc.update("INSERT INTO blocks (blocker_id, blocked_id) VALUES (?, ?)", users.get(blocker), users.get(blocked));
    }

    private Long group(String privacy, String status) {
        return jdbc.queryForObject("""
                INSERT INTO study_groups (name, privacy, requires_approval, status, created_by)
                VALUES ('g', ?, ?, ?, ?) RETURNING id""", Long.class,
                privacy, privacy.equals("PRIVATE"), status, users.get("friend"));
    }

    private void member(String group, String user, String status) {
        jdbc.update("INSERT INTO group_members (group_id, account_id, status) VALUES (?, ?, ?)",
                groups.get(group), users.get(user), status);
    }

    private void post(Long author, Long groupId, String visibility, String status, boolean anonymous) {
        jdbc.update("""
                INSERT INTO posts (author_id, group_id, content, visibility, status, is_anonymous)
                VALUES (?, ?, 'post', ?, ?, ?)""", author, groupId, visibility, status, anonymous);
    }
}
