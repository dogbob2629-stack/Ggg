package com.litestrike.mobile;

/**
 * Compatibility identifiers shared by the Lite and Full Android clients.
 * Keep these values stable when the online service is added.
 */
public final class ClientProtocol {
    public static final int VERSION = 1;
    public static final String GAME_ID = "litestrike";
    public static final String PLAYER_PROFILE_SCHEMA = "player-profile-v1";
    public static final String MATCH_SCHEMA = "match-v1";
    public static final String RATING_SCHEMA = "rating-v1";

    private ClientProtocol() {
        throw new AssertionError("No instances");
    }

    public static String editionLabel() {
        return BuildConfig.CLIENT_EDITION;
    }
}
