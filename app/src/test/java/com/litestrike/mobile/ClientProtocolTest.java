package com.litestrike.mobile;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ClientProtocolTest {
    @Test
    public void sharedGameIdentifiersRemainStable() {
        assertEquals("litestrike", ClientProtocol.GAME_ID);
        assertEquals("player-profile-v1", ClientProtocol.PLAYER_PROFILE_SCHEMA);
        assertEquals("match-v1", ClientProtocol.MATCH_SCHEMA);
        assertEquals("rating-v1", ClientProtocol.RATING_SCHEMA);
        assertEquals(1, ClientProtocol.VERSION);
    }

    @Test
    public void eachBuildIsOneOfTheTwoSupportedClients() {
        assertTrue("Unexpected client edition: " + BuildConfig.CLIENT_EDITION,
                "LITE".equals(BuildConfig.CLIENT_EDITION)
                        || "FULL".equals(BuildConfig.CLIENT_EDITION));
    }
}
