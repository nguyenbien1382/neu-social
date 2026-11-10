package vn.neu.edu.social.search.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.common.IdCount;
import vn.neu.edu.social.search.entity.SearchHistory;

import java.time.LocalDateTime;
import java.util.List;

/** Read-only search queries. The entity type is only there because Spring Data requires one. */
public interface SearchQueryRepository extends Repository<SearchHistory, Long> {

    @Query(value = SearchSql.USERS, nativeQuery = true)
    List<UserHit> searchUsers(@Param("me") Long me, @Param("text") String text,
                              @Param("pattern") String pattern, @Param("prefix") String prefix,
                              @Param("majorId") long majorId, @Param("cohort") int cohort,
                              @Param("limit") int limit, @Param("offset") int offset);

    @Query(value = SearchSql.POSTS, nativeQuery = true)
    List<IdCount> searchPosts(@Param("me") Long me, @Param("pattern") String pattern,
                              @Param("courseId") long courseId, @Param("tagId") long tagId,
                              @Param("since") LocalDateTime since,
                              @Param("limit") int limit, @Param("offset") int offset);

    @Query(value = SearchSql.DOCUMENTS, nativeQuery = true)
    List<DocumentHit> searchDocuments(@Param("me") Long me, @Param("pattern") String pattern,
                                      @Param("courseId") long courseId,
                                      @Param("since") LocalDateTime since,
                                      @Param("limit") int limit, @Param("offset") int offset);

    @Query(value = SearchSql.GROUPS, nativeQuery = true)
    List<IdCount> searchGroups(@Param("me") Long me, @Param("text") String text,
                               @Param("pattern") String pattern, @Param("prefix") String prefix,
                               @Param("courseId") long courseId, @Param("majorId") long majorId,
                               @Param("cohort") int cohort,
                               @Param("limit") int limit, @Param("offset") int offset);

    @Query(value = SearchSql.KEYWORDS, nativeQuery = true)
    List<String> suggestKeywords(@Param("me") Long me, @Param("pattern") String pattern);
}
