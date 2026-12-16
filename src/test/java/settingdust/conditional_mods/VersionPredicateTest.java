package settingdust.conditional_mods;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VersionPredicateTest {
    @Test void comparesAllComponentsAndIgnoresBuildMetadata() {
        assertTrue(VersionPredicate.parse("=1.2+abc").test("1.2.0+xyz"));
        assertTrue(VersionPredicate.parse(">1.2.0.9").test("1.2.0.10"));
        assertFalse(VersionPredicate.parse("1.2").test("1.2.1"));
    }

    @Test void requiresEveryBound() {
        var range = VersionPredicate.parse(">=1.20.1 <1.21");
        assertFalse(range.test("1.20"));
        assertTrue(range.test("1.20.1"));
        assertTrue(range.test("1.20.10"));
        assertFalse(range.test("1.21"));
        assertFalse(range.test("24w14a"));
    }

    @Test void matchesWildcardPrefixesIncludingPrereleases() {
        assertTrue(VersionPredicate.parse("*").test("24w14a"));
        assertTrue(VersionPredicate.parse("1.x.x").test("1.4.5"));
        assertTrue(VersionPredicate.parse("=1.2.X").test("1.2.0-alpha"));
        assertFalse(VersionPredicate.parse("1.2.*").test("1.3.0-alpha"));
    }

    @Test void caretKeepsMajorAndTildeAlsoKeepsMinor() {
        assertTrue(VersionPredicate.parse("^0.2.3").test("0.3"));
        assertFalse(VersionPredicate.parse("^0.2.3").test("1.0-alpha"));
        assertFalse(VersionPredicate.parse("~1.2.3").test("1.2.2"));
        assertTrue(VersionPredicate.parse("~1.2.3").test("1.2.4"));
        assertFalse(VersionPredicate.parse("~1.2.3").test("1.3"));
    }

    @Test void comparesPrereleaseIdentifiersNumericallyBeforeText() {
        assertTrue(VersionPredicate.parse(">1-rc.2 <1").test("1-rc.10"));
        assertTrue(VersionPredicate.parse("<1-alpha").test("1-42"));
        assertFalse(VersionPredicate.parse("<=1-rc").test("1-rc.1"));
        assertFalse(VersionPredicate.parse(">=1").test("1-rc"));
    }

    @Test void nonSemanticVersionsMatchLiterally() {
        assertTrue(VersionPredicate.parse("24w14a").test("24w14a"));
        assertTrue(VersionPredicate.parse(">=dev").test("dev"));
        assertFalse(VersionPredicate.parse("=dev").test("DEV"));
        assertFalse(VersionPredicate.parse(">=dev").test("dev2"));
    }

    @Test void rejectsInvalidTermsAtParseTime() {
        assertThrows(IllegalArgumentException.class, () -> VersionPredicate.parse(">dev"));
        assertThrows(IllegalArgumentException.class, () -> VersionPredicate.parse("~1.x"));
        assertThrows(IllegalArgumentException.class, () -> VersionPredicate.parse(">=1 <"));
    }
}
