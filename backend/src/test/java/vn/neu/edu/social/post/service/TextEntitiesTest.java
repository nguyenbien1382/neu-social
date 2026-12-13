package vn.neu.edu.social.post.service;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextEntitiesTest {

    @Test
    void hashtags_normalizesVietnameseNfdToNfc() {
        // "toán" in NFD (a + combining acute accent U+0301)
        String nfd = "#Toa\u0301n #Gia\u0309iTi\u0301ch";
        assertEquals(Set.of("toán", "giảitích"), TextEntities.hashtags(nfd));
        assertEquals("toán", TextEntities.normalizeTag("#Toa\u0301n"));
    }

    @Test
    void hashtags_skipsUnicodeCaseExpansionOver100Chars() {
        // U+0130 ('İ') expands to 2 chars ("i\u0307") on lowercase -> 60 chars becomes 120 chars (> VARCHAR(100))
        String expanding = "#" + "\u0130".repeat(60);
        assertTrue(TextEntities.hashtags(expanding).isEmpty());
        assertNull(TextEntities.normalizeTag(expanding));
    }

    @Test
    void hashtags_doesNotSilentlyTruncateOverlongTags() {
        String tooLong = "#" + "a".repeat(120);
        assertTrue(TextEntities.hashtags(tooLong).isEmpty());
        assertNull(TextEntities.normalizeTag(tooLong));
    }
}
