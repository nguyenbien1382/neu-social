package vn.neu.edu.social.common;

import java.util.List;

/** Keyset-paged result: nextCursor is the id to pass as "before" for the next page, or null at the end. */
public record CursorPage<T>(List<T> items, Long nextCursor) {}
