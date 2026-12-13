package vn.neu.edu.social.interaction.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.interaction.entity.SavedPost;
import vn.neu.edu.social.interaction.entity.SavedPostId;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SavedPostRepository extends JpaRepository<SavedPost, SavedPostId> {

    @Modifying
    @Query(value = "INSERT INTO saved_posts (account_id, post_id) VALUES (:accountId, :postId) ON CONFLICT (account_id, post_id) DO NOTHING",
           nativeQuery = true)
    int insertIgnore(@Param("accountId") Long accountId, @Param("postId") Long postId);

    @Modifying
    @Query("delete from SavedPost s where s.id = :id")
    int deleteIfExists(@Param("id") SavedPostId id);

    @Query(value = "SELECT id FROM saved_posts WHERE account_id = :accountId AND post_id = :postId", nativeQuery = true)
    Optional<Long> findCursorId(@Param("accountId") Long accountId, @Param("postId") Long postId);

    @Query("select s.id.postId from SavedPost s where s.id.accountId = :me and s.id.postId in :ids")
    List<Long> findSavedPostIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);
}
