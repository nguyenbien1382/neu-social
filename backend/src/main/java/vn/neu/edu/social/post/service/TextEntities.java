package vn.neu.edu.social.post.service;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mentions and hashtags inside post and comment text.
 *
 * A mention is stored as {@code @[Full Name](12)}: the composer inserts it when a person is picked, the
 * client renders it as a link, and {@link #plain} turns it back into "@Full Name" wherever plain text is
 * needed (notification previews, admin excerpts). A hashtag is {@code #word}: letters (Vietnamese ones
 * included), digits and underscores, starting at the beginning of the text or after a non-word character.
 */
public final class TextEntities {

    private TextEntities() {}

    public static final Pattern MENTION = Pattern.compile("@\\[([^\\[\\]\\n]{1,100})\\]\\((\\d{1,18})\\)");
    public static final Pattern HASHTAG = Pattern.compile("(?<![\\p{L}\\p{N}_#&/])#([\\p{L}\\p{N}_]{1,100})");

    private static final int MAX_MENTIONS = 20;
    private static final int MAX_HASHTAGS = 20;

    /** Ids of the people mentioned, in order, at most 20. */
    public static Set<Long> mentionedIds(String text) {
        Set<Long> ids = new LinkedHashSet<>();
        if (text == null) return ids;
        Matcher m = MENTION.matcher(text);
        while (m.find() && ids.size() < MAX_MENTIONS) {
            ids.add(Long.valueOf(m.group(2)));
        }
        return ids;
    }

    /**
     * Distinct hashtags, lower-cased, at most 20. Digits-only tags (#1, #2024) are skipped:
     * they are usually numbering, not topics. Mention markup is removed first so "(12)" is never read.
     */
    public static Set<String> hashtags(String text) {
        Set<String> tags = new LinkedHashSet<>();
        if (text == null) return tags;
        Matcher m = HASHTAG.matcher(MENTION.matcher(text).replaceAll(" "));
        while (m.find() && tags.size() < MAX_HASHTAGS) {
            String tag = m.group(1);
            if (tag.chars().allMatch(Character::isDigit)) continue;
            tags.add(tag.toLowerCase(Locale.ROOT));
        }
        return tags;
    }

    /** "@[Nguyễn Văn A](12) xem này" -> "@Nguyễn Văn A xem này". */
    public static String plain(String text) {
        if (text == null) return null;
        return MENTION.matcher(text).replaceAll(r -> Matcher.quoteReplacement("@" + r.group(1)));
    }

    /** A hashtag as typed in a URL or search box: without '#', lower-cased; null if it is not a valid tag. */
    public static String normalizeTag(String raw) {
        if (raw == null) return null;
        String tag = raw.trim();
        if (tag.startsWith("#")) tag = tag.substring(1);
        if (!tag.matches("[\\p{L}\\p{N}_]{1,100}")) return null;
        return tag.toLowerCase(Locale.ROOT);
    }
}
