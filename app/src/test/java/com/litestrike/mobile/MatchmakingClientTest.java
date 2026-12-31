package com.litestrike.mobile;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public final class MatchmakingClientTest {
    @Test
    public void parsesWaitingTicket() throws Exception {
        JSONObject response = new JSONObject();
        response.put("ticket_id", "ticket-123");
        response.put("status", "waiting");
        response.put("mode", "ranked");
        response.put("team_size", 3);
        MatchmakingClient.QueueTicket ticket = MatchmakingClient.parseTicket(response);
        assertEquals("ticket-123", ticket.ticketId);
        assertEquals("waiting", ticket.status);
        assertEquals("ranked", ticket.mode);
        assertEquals(3, ticket.teamSize);
        assertNull(ticket.matchId);
    }

    @Test
    public void parsesMatchedTicketAndRoomId() throws Exception {
        JSONObject response = new JSONObject();
        response.put("ticket_id", "ticket-456");
        response.put("status", "matched");
        response.put("mode", "casual");
        response.put("team_size", 2);
        response.put("match_id", "room-789");
        MatchmakingClient.QueueTicket ticket = MatchmakingClient.parseTicket(response);
        assertEquals("matched", ticket.status);
        assertEquals("room-789", ticket.matchId);
    }

    @Test
    public void rejectsUnknownOrIncompleteQueueResponses() throws Exception {
        JSONObject unknown = new JSONObject().put("status", "processing");
        JSONObject missingId = new JSONObject().put("status", "waiting")
                .put("mode", "casual").put("team_size", 1);
        JSONObject badSize = new JSONObject().put("ticket_id", "t")
                .put("status", "waiting").put("mode", "casual").put("team_size", 6);
        assertThrows(JSONException.class, () -> MatchmakingClient.parseTicket(unknown));
        assertThrows(JSONException.class, () -> MatchmakingClient.parseTicket(missingId));
        assertThrows(JSONException.class, () -> MatchmakingClient.parseTicket(badSize));
    }
}
