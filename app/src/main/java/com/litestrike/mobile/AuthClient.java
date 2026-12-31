package com.litestrike.mobile;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class AuthClient {
    private AuthClient() {}

    public static boolean isConfigured() {
        return BuildConfig.SUPABASE_URL != null
                && BuildConfig.SUPABASE_URL.startsWith("https://")
                && BuildConfig.SUPABASE_PUBLISHABLE_KEY != null
                && BuildConfig.SUPABASE_PUBLISHABLE_KEY.startsWith("sb_publishable_");
    }

    public static Result register(Context context, String email, String password,
                                  String displayName) throws Exception {
        requireConfigured();
        JSONObject meta = new JSONObject();
        meta.put("display_name", displayName.trim());
        JSONObject body = new JSONObject();
        body.put("email", email.trim());
        body.put("password", password);
        body.put("data", meta);

        JSONObject response = post("auth/v1/signup", body, null);
        if (response.has("access_token") && response.has("refresh_token")) {
            storeSession(context, response);
            return new Result(true, "Аккаунт создан. Вход выполнен.");
        }
        return new Result(false,
                "Аккаунт создан. Подтверди email по письму, затем войди.");
    }

    public static Result signIn(Context context, String email, String password)
            throws Exception {
        requireConfigured();
        JSONObject body = new JSONObject();
        body.put("email", email.trim());
        body.put("password", password);
        JSONObject response = post("auth/v1/token?grant_type=password", body, null);
        storeSession(context, response);
        return new Result(true, "Вход выполнен. Профиль один для Lite и Full.");
    }

    public static void signOut(Context context) throws Exception {
        AuthSessionStore.Session session = AuthSessionStore.load(context);
        try {
            if (session != null && isConfigured()) {
                post("auth/v1/logout", new JSONObject(), session.accessToken);
            }
        } finally {
            AuthSessionStore.clear(context);
        }
    }

    private static void storeSession(Context context, JSONObject response) throws Exception {
        String access = response.optString("access_token", "");
        String refresh = response.optString("refresh_token", "");
        JSONObject user = response.optJSONObject("user");
        String id = user == null ? "" : user.optString("id", "");
        if (access.isEmpty() || refresh.isEmpty() || id.isEmpty()) {
            throw new IOException("Сессия ещё не создана. Проверь подтверждение email.");
        }
        AuthSessionStore.save(context, access, refresh, id);
    }

    private static JSONObject post(String path, JSONObject body, String accessToken)
            throws IOException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(BuildConfig.SUPABASE_URL.replaceAll("/+$", "") + "/" + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            if (accessToken != null) {
                connection.setRequestProperty("Authorization", "Bearer " + accessToken);
            }

            try (OutputStream output = connection.getOutputStream()) {
                output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int status = connection.getResponseCode();
            InputStream responseStream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String responseText = read(responseStream);
            if (status < 200 || status >= 300) {
                String message = "Ошибка сервера (" + status + ")";
                try {
                    JSONObject error = new JSONObject(responseText);
                    message = error.optString("msg",
                            error.optString("message",
                                    error.optString("error_description", message)));
                } catch (Exception ignored) {
                    // Do not expose raw server response or credentials.
                }
                throw new IOException(message);
            }
            return responseText.isEmpty() ? new JSONObject() : new JSONObject(responseText);
        } catch (IOException error) {
            throw error;
        } catch (Exception error) {
            throw new IOException("Не удалось обработать ответ сервера.", error);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String read(InputStream input) throws IOException {
        if (input == null) return "";
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = stream.read(buffer)) != -1) output.write(buffer, 0, count);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void requireConfigured() throws IOException {
        if (!isConfigured()) throw new IOException("Сервер аккаунтов ещё не подключён.");
    }

    public static final class Result {
        public final boolean signedIn;
        public final String message;
        Result(boolean signedIn, String message) {
            this.signedIn = signedIn;
            this.message = message;
        }
    }
}
