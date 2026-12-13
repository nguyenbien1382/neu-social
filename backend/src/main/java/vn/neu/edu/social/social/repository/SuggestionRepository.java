package vn.neu.edu.social.social.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import vn.neu.edu.social.social.entity.Follow;
import vn.neu.edu.social.social.entity.FollowId;

import java.util.List;

/** "Có thể bạn biết": people a new user is likely to know. */
public interface SuggestionRepository extends Repository<Follow, FollowId> {

    interface PersonRow {
        Long getId();
        Long getMutual();
        Boolean getSameClass();
        Boolean getSameMajor();
        Boolean getSameCohort();
    }

    /**
     * Active students who are not me, not already a friend or a pending request (either way), not
     * blocked either way and not someone I already follow. Ranked by mutual friends, then the same
     * class, major and cohort; newest accounts break ties, so a brand-new user still sees someone.
     */
    @Query(value = """
            SELECT x.id AS "id", x.mutual AS "mutual", x.same_class AS "sameClass",
                   x.same_major AS "sameMajor", x.same_cohort AS "sameCohort"
            FROM (
                SELECT p.account_id AS id,
                       (SELECT count(*) FROM friendships f1
                        JOIN friendships f2 ON f2.status = 'ACCEPTED'
                         AND (CASE WHEN f2.sender_id = p.account_id THEN f2.receiver_id ELSE f2.sender_id END)
                           = (CASE WHEN f1.sender_id = :me THEN f1.receiver_id ELSE f1.sender_id END)
                         AND (f2.sender_id = p.account_id OR f2.receiver_id = p.account_id)
                        JOIN accounts ma ON ma.id = (CASE WHEN f1.sender_id = :me THEN f1.receiver_id ELSE f1.sender_id END)
                         AND ma.status = 'ACTIVE'
                        WHERE f1.status = 'ACCEPTED' AND (f1.sender_id = :me OR f1.receiver_id = :me)
                          AND NOT EXISTS (SELECT 1 FROM blocks b1
                                          WHERE (b1.blocker_id = f1.sender_id AND b1.blocked_id = f1.receiver_id)
                                             OR (b1.blocker_id = f1.receiver_id AND b1.blocked_id = f1.sender_id))
                          AND NOT EXISTS (SELECT 1 FROM blocks b2
                                          WHERE (b2.blocker_id = f2.sender_id AND b2.blocked_id = f2.receiver_id)
                                             OR (b2.blocker_id = f2.receiver_id AND b2.blocked_id = f2.sender_id))) AS mutual,
                       (p.visibility = 'PUBLIC' AND me.class_name IS NOT NULL AND p.class_name = me.class_name
                        AND p.cohort IS NOT DISTINCT FROM me.cohort) AS same_class,
                       (p.visibility = 'PUBLIC' AND me.major_id IS NOT NULL AND p.major_id = me.major_id) AS same_major,
                       (p.visibility = 'PUBLIC' AND me.cohort IS NOT NULL AND p.cohort = me.cohort) AS same_cohort
                FROM profiles p
                JOIN accounts a ON a.id = p.account_id AND a.status = 'ACTIVE' AND a.role = 'USER'
                CROSS JOIN (SELECT class_name, major_id, cohort FROM profiles WHERE account_id = :me) me
                WHERE p.account_id <> :me
                  AND NOT EXISTS (SELECT 1 FROM friendships f
                                  WHERE (f.sender_id = :me AND f.receiver_id = p.account_id)
                                     OR (f.sender_id = p.account_id AND f.receiver_id = :me))
                  AND NOT EXISTS (SELECT 1 FROM blocks b
                                  WHERE (b.blocker_id = :me AND b.blocked_id = p.account_id)
                                     OR (b.blocker_id = p.account_id AND b.blocked_id = :me))
                  AND NOT EXISTS (SELECT 1 FROM follows fo
                                  WHERE fo.follower_id = :me AND fo.following_id = p.account_id)
            ) x
            ORDER BY (x.mutual * 3 + CASE WHEN x.same_class THEN 4 ELSE 0 END
                      + CASE WHEN x.same_major THEN 2 ELSE 0 END
                      + CASE WHEN x.same_cohort THEN 1 ELSE 0 END) DESC,
                     x.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<PersonRow> people(@Param("me") Long me, @Param("limit") int limit);
}
