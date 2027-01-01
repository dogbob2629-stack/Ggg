package com.litestrike.mobile;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Edition-neutral online queue screen. Network calls always run off the UI thread.
 */
public final class MatchmakingActivity extends Activity {
    private static final long POLL_INTERVAL_MS = 3000L;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable pollTask = this::pollQueue;

    private Spinner modeSpinner;
    private Spinner teamSizeSpinner;
    private TextView accountState;
    private TextView queueState;
    private Button joinButton;
    private Button cancelButton;

    private boolean queueActive;
    private boolean requestInFlight;
    private boolean screenResumed;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(14), dp(22), dp(18));
        root.setBackgroundColor(Color.rgb(8, 14, 25));
        scroll.addView(root);

        root.addView(label("СЕТЕВАЯ ИГРА", 28, Color.rgb(65, 220, 255), true));
        root.addView(label("ОДНА ОЧЕРЕДЬ ДЛЯ LITE И FULL", 13, Color.WHITE, false));

        accountState = label("", 14, Color.rgb(190, 215, 235), false);
        accountState.setPadding(0, dp(12), 0, dp(8));
        root.addView(accountState);

        root.addView(label("РЕЖИМ", 13, Color.rgb(65, 220, 255), true));
        modeSpinner = spinner(new String[]{"Обычный матч", "Рейтинговый матч"});
        root.addView(modeSpinner);

        root.addView(label("РАЗМЕР КОМАНДЫ", 13, Color.rgb(65, 220, 255), true));
        teamSizeSpinner = spinner(new String[]{
                "1 на 1", "2 на 2", "3 на 3", "4 на 4", "5 на 5"
        });
        root.addView(teamSizeSpinner);

        joinButton = button("НАЙТИ МАТЧ");
        cancelButton = button("ОТМЕНИТЬ ПОИСК");
        Button accountButton = button("АККАУНТ / ВХОД");
        Button backButton = button("НАЗАД В МЕНЮ");
        root.addView(joinButton);
        root.addView(cancelButton);
        root.addView(accountButton);
        root.addView(backButton);

        queueState = label("Выбери режим и размер команды.", 15, Color.WHITE, false);
        queueState.setPadding(0, dp(16), 0, dp(10));
        root.addView(queueState);

        root.addView(label(
                "Lite и Full используют общие аккаунты и поиск матча. "
                        + "Для поиска нужен интернет.",
                12, Color.LTGRAY, false));

        joinButton.setOnClickListener(v -> joinQueue());
        cancelButton.setOnClickListener(v -> cancelQueue());
        accountButton.setOnClickListener(v ->
                startActivity(new android.content.Intent(this, AccountActivity.class)));
        backButton.setOnClickListener(v -> finish());

        setContentView(scroll);
        refreshAccountState();
        updateButtons();
    }

    @Override
    protected void onResume() {
        super.onResume();
        screenResumed = true;
        refreshAccountState();
        if (queueActive) schedulePoll(0L);
    }

    @Override
    protected void onPause() {
        screenResumed = false;
        mainHandler.removeCallbacks(pollTask);
        super.onPause();
    }

    private void refreshAccountState() {
        boolean signedIn = false;
        try {
            AuthSessionStore.Session session = AuthSessionStore.load(this);
            signedIn = session != null && session.accessToken != null
                    && !session.accessToken.isEmpty();
        } catch (Exception ignored) {
            AuthSessionStore.clear(this);
        }

        if (!AuthClient.isConfigured()) {
            accountState.setText("Сервер аккаунтов не настроен. Сетевой поиск пока недоступен.");
        } else if (!signedIn) {
            accountState.setText("Сначала войди или создай аккаунт. Один аккаунт работает в Lite и Full.");
        } else {
            accountState.setText("Аккаунт подключён. Можно искать общий матч Lite + Full.");
        }
        updateButtons();
    }

    private void joinQueue() {
        if (!AuthClient.isConfigured()) {
            queueState.setText("Сервер аккаунтов ещё не подключён.");
            return;
        }
        try {
            AuthSessionStore.Session session = AuthSessionStore.load(this);
            if (session == null || session.accessToken.isEmpty()) {
                queueState.setText("Сначала войди в аккаунт.");
                return;
            }
        } catch (Exception error) {
            queueState.setText("Не удалось прочитать сохранённую сессию. Войди снова.");
            return;
        }

        final String mode = modeSpinner.getSelectedItemPosition() == 1 ? "ranked" : "casual";
        final int teamSize = teamSizeSpinner.getSelectedItemPosition() + 1;
        final String requestId = UUID.randomUUID().toString().replace("-", "");
        queueActive = true;
        requestInFlight = true;
        queueState.setText("Подключаемся к очереди...");
        updateButtons();

        worker.execute(() -> {
            try {
                MatchmakingClient.QueueTicket ticket =
                        MatchmakingClient.join(this, mode, teamSize, requestId);
                runOnUiThread(() -> {
                    requestInFlight = false;
                    showTicket(ticket);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    requestInFlight = false;
                    queueActive = false;
                    queueState.setText(message(error, "Не удалось подключиться к очереди."));
                    updateButtons();
                });
            }
        });
    }

    private void pollQueue() {
        if (!queueActive || requestInFlight || !screenResumed) return;
        requestInFlight = true;
        worker.execute(() -> {
            try {
                MatchmakingClient.QueueTicket ticket = MatchmakingClient.getStatus(this);
                runOnUiThread(() -> {
                    requestInFlight = false;
                    if (!queueActive) return;
                    showTicket(ticket);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    requestInFlight = false;
                    if (!queueActive) return;
                    queueState.setText(message(error, "Связь с очередью потеряна. Повторяем..."));
                    schedulePoll(POLL_INTERVAL_MS * 2);
                });
            }
        });
    }

    private void showTicket(MatchmakingClient.QueueTicket ticket) {
        if ("waiting".equals(ticket.status)) {
            queueActive = true;
            queueState.setText("Ищем соперников... Режим: "
                    + ("ranked".equals(ticket.mode) ? "рейтинговый" : "обычный")
                    + ", команда: " + ticket.teamSize + " на " + ticket.teamSize + ".");
            updateButtons();
            schedulePoll(POLL_INTERVAL_MS);
        } else if ("matched".equals(ticket.status)) {
            queueActive = false;
            String room = ticket.matchId == null ? "не указан" : ticket.matchId;
            queueState.setText("МАТЧ НАЙДЕН! ID комнаты: " + room
                    + ". Игровой сервер и подключение к комнате ещё не реализованы.");
            updateButtons();
        } else if ("cancelled".equals(ticket.status) || "not_queued".equals(ticket.status)) {
            queueActive = false;
            queueState.setText("Поиск не активен. Можно начать новый.");
            updateButtons();
        } else {
            queueState.setText("Сервер вернул неизвестное состояние очереди.");
            queueActive = false;
            updateButtons();
        }
    }

    private void cancelQueue() {
        mainHandler.removeCallbacks(pollTask);
        queueActive = false;
        if (!AuthClient.isConfigured()) {
            queueState.setText("Сервер аккаунтов не настроен.");
            updateButtons();
            return;
        }
        requestInFlight = true;
        updateButtons();
        worker.execute(() -> {
            try {
                boolean cancelled = MatchmakingClient.cancel(this);
                runOnUiThread(() -> {
                    requestInFlight = false;
                    queueState.setText(cancelled
                            ? "Поиск отменён."
                            : "Активной заявки для отмены нет.");
                    updateButtons();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    requestInFlight = false;
                    queueState.setText(message(error, "Не удалось отменить поиск."));
                    updateButtons();
                });
            }
        });
    }

    private void schedulePoll(long delayMs) {
        mainHandler.removeCallbacks(pollTask);
        if (queueActive && screenResumed) mainHandler.postDelayed(pollTask, delayMs);
    }

    private void updateButtons() {
        boolean configured = AuthClient.isConfigured();
        boolean busy = requestInFlight;
        if (joinButton != null) joinButton.setEnabled(configured && !busy && !queueActive);
        if (cancelButton != null) cancelButton.setEnabled(configured && !busy && queueActive);
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(4);
        params.bottomMargin = dp(8);
        spinner.setLayoutParams(params);
        return spinner;
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.topMargin = dp(6);
        button.setLayoutParams(params);
        return button;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD);
        return view;
    }

    private String message(Exception error, String fallback) {
        String value = error.getMessage();
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(pollTask);
        worker.shutdownNow();
        super.onDestroy();
    }
}
