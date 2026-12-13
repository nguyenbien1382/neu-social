package vn.neu.edu.social.common;

/** Shared bounds for page/size query parameters so oversized offsets cannot overflow JPA paging. */
public final class Paging {

    public static final int MAX_PAGE = 10_000;

    private Paging() {}

    public static int page(int page) {
        return Math.min(Math.max(page, 0), MAX_PAGE);
    }

    public static int size(int size, int max) {
        return Math.max(1, Math.min(size, max));
    }
}
