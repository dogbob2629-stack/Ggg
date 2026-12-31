package com.litestrike.mobile;

import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Edition-neutral JSON contract for the first matchmaking service.
 * The server must derive player identity from the authenticated token, never this payload.
 */
public final class MatchmakingProtocol {
    public static final String QUEUE_SCHEMA = "queue-request-v1";
    public static final int MAX_MESSAGE_BYTES = 16 * 1024;
    private static final Set<String> MODES =
            new HashSet<>(Arrays.asList("casual", "ranked"));
    private static final Set<String> SERVER_TYPES = new HashSet<>(Arrays.asList(
            "queue.accepted", "queue.waiting", "room.found", "error"));

    private MatchmakingProtocol() {
        throw new AssertionError("No instances");
    }

    /** Creates the same queue message for Lite and Full; edition is deliberately omitted. */
    public static String createQueueJoin(String mode, int teamSize, String requestId)
            throws JSONException {
        if (mode == null || !MODES.contains(mode)) {
            throw new IllegalArgumentException("Unsupported matchmaking mode.");
        }
        if (teamSize < 1 || teamSize > 5) {
            throw new IllegalArgumentException("Team size must be from 1 to 5.");
        }
        requireRequestId(requestId);

        JSONObject payload = new JSONObject();
        payload.put("schema", QUEUE_SCHEMA);
        payload.put("mode", mode);
        payload.put("team_size", teamSize);

        JSONObject envelope = new JSONObject();
        envelope.put("game_id", ClientProtocol.GAME_ID);
        envelope.put("protocol_version", ClientProtocol.VERSION);
        envelope.put("type", "queue.join");
        envelope.put("request_id", requestId);
        envelope.put("payload", payload);
        String encoded = envelope.toString();
        if (encoded.getBytes(StandardCharsets.UTF_8).length > MAX_MESSAGE_BYTES) {
            throw new IllegalArgumentException("Message is too large.");
        }
        return encoded;
    }

    /** Validates a server envelope before game code is allowed to consume its payload. */
    public static JSONObject parseServerMessage(String raw) throws JSONException {
        if (raw == null || raw.getBytes(StandardCharsets.UTF_8).length > MAX_MESSAGE_BYTES) {
            throw new IllegalArgumentException("Invalid or oversized server message.");
        }
        JSONObject envelope = new JSONObject(raw);
        if (!ClientProtocol.GAME_ID.equals(envelope.optString("game_id"))) {
            throw new IllegalArgumentException("Message belongs to another game.");
        }
        if (envelope.optInt("protocol_version", -1) != ClientProtocol.VERSION) {
            throw new IllegalArgumentException("Unsupported multiplayer protocol version.");
        }
        String type = envelope.optString("type", "");
        if (!SERVER_TYPES.contains(type)) {
            throw new IllegalArgumentException("Unsupported server message type.");
        }
        requireRequestId(envelope.optString("request_id", ""));
        if (!(envelope.opt("payload") instanceof JSONObject)) {
            throw new IllegalArgumentException("Server message payload is missing.");
        }
        return envelope;
    }

    private static void requireRequestId(String requestId) {
        if (requestId == null || !requestId.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Invalid request identifier.");
        }
    }
}
