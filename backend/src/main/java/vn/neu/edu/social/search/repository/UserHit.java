package vn.neu.edu.social.search.repository;

/** One row of the user search: who, whether we are friends, and the total match count. */
public interface UserHit {
    Long getId();
    Boolean getFriend();
    Long getTotal();
}
