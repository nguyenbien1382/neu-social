package vn.neu.edu.social.search.dto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC07: turning what the user typed into LIKE patterns. */
class SearchTermTest {

    @Test
    void trimsLowercasesAndCollapsesSpaces() {
        SearchTerm t = SearchTerm.of("  Nguyễn   Văn  An ");

        assertEquals("nguyễn văn an", t.text());
        assertEquals("%nguyễn%văn%an%", t.contains());
        assertEquals("nguyễn%văn%an%", t.prefix());
    }

    @Test
    void escapesLikeWildcardsTypedByTheUser() {
        SearchTerm t = SearchTerm.of("50%_!");

        assertEquals("%50!%!_!!%", t.contains());
    }

    @Test
    void keywordsUnderTwoCharactersAreTooShort() {
        assertTrue(SearchTerm.of("a").tooShort());
        assertTrue(SearchTerm.of(null).tooShort());
        assertTrue(SearchTerm.of("   ").tooShort());
        assertFalse(SearchTerm.of("an").tooShort());
    }
}
