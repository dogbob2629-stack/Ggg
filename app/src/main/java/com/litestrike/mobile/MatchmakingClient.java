package com.litestrike.mobile;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Authenticated Supabase RPC transport for the shared Lite/Full matchmaking queue.
 * Call these methods from a worker thread; they perform blocking HTTPS requests.
 */
public final class MatchmakingClient {
    private MatchmakingClient() { }

    public static QueueTicket join(Context context, String mode, int teamSize,
                                   String requestId) throws Exception {
        // Reuse the protocol validator so both editions send identical queue settings.
        MatchmakingProtocol.createQueueJoin(mode, teamSize, requestId);
        JSONObject args = new JSONObject();
        args.put("p_mode", mode);
        args.put("p_team_size", teamSize);
        args.put("p_request_id", requestId);
        return parseTicket(rpc(context, "join_matchmaking_queue", args));
    }

    public static QueueTicket getStatus(Context context) throws Exception {
        JSONObject result = rpc(context, "get_matchmaking_queue_status", new JSONObject());
        String status = result.optString("status", "");
        if ("not_queued".equals(status)) return QueueTicket.notQueued();
        return parseTicket(result);
    }

    public static boolean cancel(Context context) throws Exception {
        JSONObject result = rpc(context, "cancel_matchmaking_queue", new JSONObject());
        return result.optBoolean("cancelled", false);
    }

    static QueueTicket parseTicket(JSONObject result) throws JSONException {
        String status = result.optString("status", "");
        if (!"waiting".equals(status) && !"matched".equals(status)
                && !"cancelled".equals(status)) {
            throw new JSONException("Unknown matchmaking queue status.");
        }
        String ticketId = result.optString("ticket_id", "");
        String mode = result.optString("mode", "");
        int teamSize = result.optInt("team_size", 0);
        if (ticketId.isEmpty() || (!"casual".equals(mode) && !"ranked".equals(mode))
                || teamSize < 1 || teamSize > 5) {
            throw new JSONException("Incomplete matchmaking queue response.");
        }
        String matchId = result.optString("match_id", "");
        return new QueueTicket(ticketId, status, mode, teamSize,
                matchId.isEmpty() ? null : matchId);
    }

    private static JSONObject rpc(Context context, String function, JSONObject args)
            throws Exception {
        if (!AuthClient.isConfigured()) {
            throw new IOException("Сервер аккаунтов ещё не подключён.");
        }
        AuthSessionStore.Session session = AuthSessionStore.load(context);
        if (session == null || session.accessToken == null || session.accessToken.isEmpty()) {
            throw new IOException("Сначала войди в аккаунт.");
        }

        HttpURLConnection connection = null;
        try {
            String base = BuildConfig.SUPABASE_URL.replaceAll("/+$", "");
            URL url = new URL(base + "/rest/v1/rpc/" + function);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Authorization", "Bearer " + session.accessToken);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            try (OutputStream output = connection.getOutputStream()) {
                output.write(args.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String body = read(stream);
            if (code < 200 || code >= 300) {
                throw new IOException(serverMessage(body, code));
            }
            JSONObject result = new JSONObject(body);
            // PostgREST returns jsonb as a JSON object; never trust an empty response.
            if (result.length() == 0) throw new IOException("Сервер вернул пустой ответ.");
            return result;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String serverMessage(String body, int code) {
        try {
            JSONObject error = new JSONObject(body);
            String message = error.optString("message",
                    error.optString("msg", error.optString("error", "")));
            if (!message.isEmpty()) return message;
        } catch (Exception ignored) { }
        return "Ошибка сервера очереди (" + code + ").";
    }

    private static String read(InputStream input) throws IOException {
        if (input == null) return "";
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                if (output.size() > 16 * 1024) {
                    throw new IOException("Ответ сервера слишком большой.");
                }
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    public static final class QueueTicket {
        public final String ticketId;
        public final String status;
        public final String mode;
        public final int teamSize;
        public final String matchId;

        private QueueTicket(String id, String state, String queueMode,
                            int size, String roomId) {
            ticketId = id;
            status = state;
            mode = queueMode;
            teamSize = size;
            matchId = roomId;
        }

        private static QueueTicket notQueued() {
            return new QueueTicket("", "not_queued", "", 0, null);
        }
    }
}
