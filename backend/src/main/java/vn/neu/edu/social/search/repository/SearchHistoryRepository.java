package vn.neu.edu.social.search.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.search.entity.SearchHistory;

import java.util.List;

public interface SearchHistoryRepository extends JpaRepository<SearchHistory, Long> {

    List<SearchHistory> findByAccountIdOrderByIdDesc(Long accountId, Pageable limit);

    @Modifying
    @Query("delete from SearchHistory h where h.accountId = :me and lower(h.keyword) = lower(:keyword)")
    void deleteKeyword(@Param("me") Long me, @Param("keyword") String keyword);

    /** Keeps only the newest :keep keywords of one user. */
    @Modifying
    @Query(value = """
            DELETE FROM search_histories
            WHERE account_id = :me
              AND id NOT IN (SELECT id FROM search_histories
                             WHERE account_id = :me ORDER BY id DESC LIMIT :keep)
            """, nativeQuery = true)
    void trim(@Param("me") Long me, @Param("keep") int keep);

    long deleteByIdAndAccountId(Long id, Long accountId);

    long deleteByAccountId(Long accountId);
}
