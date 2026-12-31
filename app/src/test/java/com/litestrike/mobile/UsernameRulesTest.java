package com.litestrike.mobile;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
public class UsernameRulesTest {
    @Test public void normalizesCaseAndWhitespace() {
        assertEquals("player_123", UsernameRules.normalize("  Player_123  "));
    }
    @Test public void rejectsShortNames() { assertInvalid("ab"); }
    @Test public void rejectsEmailAddresses() { assertInvalid("player@example.com"); }
    @Test public void rejectsSpacesAndSymbols() { assertInvalid("bad name!"); }
    private void assertInvalid(String value) {
        try { UsernameRules.normalize(value); fail("Expected invalid username: " + value); }
        catch (IllegalArgumentException expected) { }
    }
}
