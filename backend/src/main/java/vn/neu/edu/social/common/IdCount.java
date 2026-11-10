package vn.neu.edu.social.common;

/** One row of a "count per ID" query. */
public interface IdCount {
    Long getId();
    Long getTotal();
}
