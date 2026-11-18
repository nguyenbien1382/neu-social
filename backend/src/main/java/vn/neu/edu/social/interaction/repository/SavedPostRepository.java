package vn.neu.edu.social.interaction.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.interaction.entity.SavedPost;
import vn.neu.edu.social.interaction.entity.SavedPostId;

import java.util.Collection;
import java.util.List;

public interface SavedPostRepository extends JpaRepository<SavedPost, SavedPostId> {

    @Query("select s.id.postId from SavedPost s where s.id.accountId = :me and s.id.postId in :ids")
    List<Long> findSavedPostIds(@Param("me") Long me, @Param("ids") Collection<Long> ids);
}
