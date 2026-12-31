package com.litestrike.mobile;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

public final class MatchmakingProtocolTest {
    @Test
    public void queueRequestUsesSharedIdentityAndOmitsClientEdition() throws Exception {
        JSONObject message = new JSONObject(
                MatchmakingProtocol.createQueueJoin("ranked", 5, "req_123"));
        assertEquals(ClientProtocol.GAME_ID, message.getString("game_id"));
        assertEquals(ClientProtocol.VERSION, message.getInt("protocol_version"));
        assertEquals("queue.join", message.getString("type"));
        assertEquals("req_123", message.getString("request_id"));
        JSONObject payload = message.getJSONObject("payload");
        assertEquals(MatchmakingProtocol.QUEUE_SCHEMA, payload.getString("schema"));
        assertEquals("ranked", payload.getString("mode"));
        assertEquals(5, payload.getInt("team_size"));
        assertFalse("Edition must not split Lite and Full queues",
                message.has("client_edition"));
    }

    @Test
    public void supportsAllRequestedTeamSizes() throws Exception {
        for (int size = 1; size <= 5; size++) {
            JSONObject message = new JSONObject(
                    MatchmakingProtocol.createQueueJoin("casual", size, "q" + size));
            assertEquals(size, message.getJSONObject("payload").getInt("team_size"));
        }
    }

    @Test
    public void rejectsUnknownModeInvalidTeamSizeAndBadRequestId() {
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.createQueueJoin("unknown", 1, "id"));
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.createQueueJoin("casual", 0, "id"));
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.createQueueJoin("casual", 6, "id"));
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.createQueueJoin("casual", 2, "bad id"));
    }

    @Test
    public void validatesServerEnvelopeBeforeReturningIt() throws Exception {
        JSONObject valid = new JSONObject();
        valid.put("game_id", ClientProtocol.GAME_ID);
        valid.put("protocol_version", ClientProtocol.VERSION);
        valid.put("type", "queue.waiting");
        valid.put("request_id", "req-1");
        valid.put("payload", new JSONObject().put("position", 3));
        assertEquals("queue.waiting",
                MatchmakingProtocol.parseServerMessage(valid.toString()).getString("type"));
    }

    @Test
    public void rejectsWrongGameVersionTypeAndMissingPayload() throws Exception {
        JSONObject base = new JSONObject();
        base.put("game_id", ClientProtocol.GAME_ID);
        base.put("protocol_version", ClientProtocol.VERSION);
        base.put("type", "queue.accepted");
        base.put("request_id", "req-1");
        base.put("payload", new JSONObject());
        JSONObject wrongGame = new JSONObject(base.toString()).put("game_id", "other");
        JSONObject wrongVersion = new JSONObject(base.toString()).put("protocol_version", 2);
        JSONObject wrongType = new JSONObject(base.toString()).put("type", "arbitrary.command");
        JSONObject missingPayload = new JSONObject(base.toString());
        missingPayload.remove("payload");
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.parseServerMessage(wrongGame.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.parseServerMessage(wrongVersion.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.parseServerMessage(wrongType.toString()));
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.parseServerMessage(missingPayload.toString()));
    }

    @Test
    public void rejectsOversizedAndMalformedMessages() {
        assertThrows(IllegalArgumentException.class,
                () -> MatchmakingProtocol.parseServerMessage(repeat("x",
                        MatchmakingProtocol.MAX_MESSAGE_BYTES + 1)));
        assertThrows(JSONException.class,
                () -> MatchmakingProtocol.parseServerMessage("{broken"));
    }

    private static String repeat(String value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }
}
