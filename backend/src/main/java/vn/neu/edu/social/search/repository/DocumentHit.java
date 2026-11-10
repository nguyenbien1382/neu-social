package vn.neu.edu.social.search.repository;

/** One row of the document search: the file, the post it is attached to, and the total match count. */
public interface DocumentHit {
    Long getFileId();
    Long getPostId();
    Long getTotal();
}
