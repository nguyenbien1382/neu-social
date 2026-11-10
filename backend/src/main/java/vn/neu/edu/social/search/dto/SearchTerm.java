package vn.neu.edu.social.search.dto;

import java.util.Locale;

/**
 * What the user typed, turned into the three strings the queries need.
 * text     = cleaned keyword, e.g. "nguyen an"
 * contains = LIKE pattern,    e.g. "%nguyen%an%"
 * prefix   = LIKE pattern,    e.g. "nguyen%an%"
 */
public record SearchTerm(String text, String contains, String prefix) {

    public static final int MIN_LENGTH = 2;

    public static SearchTerm of(String raw) {
        String text = (raw == null) ? "" : raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (text.length() > 100) text = text.substring(0, 100);

        // "!" is the LIKE escape character, so a typed % or _ is matched literally
        String escaped = text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        String wild = escaped.replace(" ", "%");               // decision 2
        return new SearchTerm(text, "%" + wild + "%", wild + "%");
    }

    public boolean tooShort() {
        return text.length() < MIN_LENGTH;
    }
}
