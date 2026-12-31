package com.litestrike.mobile;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AccountActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private EditText nameField;
    private EditText passwordField;
    private TextView status;
    private Button signIn;
    private Button register;
    private Button signOut;
    private Button refresh;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(18), dp(24), dp(18));
        root.setBackgroundColor(Color.rgb(8, 14, 25));
        scroll.addView(root);
        root.addView(label("LITESTRIKE", 30, Color.rgb(65, 220, 255), true));
        root.addView(label("ОДИН АККАУНТ ДЛЯ LITE И FULL", 14, Color.WHITE, false));
        nameField = field("Имя пользователя", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        passwordField = field("Пароль", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(nameField);
        root.addView(passwordField);
        signIn = button("ВОЙТИ");
        register = button("СОЗДАТЬ АККАУНТ");
        signOut = button("ВЫЙТИ ИЗ АККАУНТА");
        refresh = button("ПРОВЕРИТЬ ОНЛАЙН-СЕССИЮ");
        root.addView(signIn); root.addView(register); root.addView(signOut); root.addView(refresh);
        status = label("", 14, Color.rgb(205, 220, 235), false);
        status.setPadding(0, dp(12), 0, dp(12));
        root.addView(status);
        Button offline = button("ПРОДОЛЖИТЬ ОФЛАЙН");
        root.addView(offline);
        offline.setOnClickListener(v -> finish());
        signIn.setOnClickListener(v -> authenticate(false));
        register.setOnClickListener(v -> authenticate(true));
        signOut.setOnClickListener(v -> signOut());
        refresh.setOnClickListener(v -> refreshSession());
        refresh.setOnClickListener(v -> refreshSession());
        if (!AuthClient.isConfigured()) {
            setAuthEnabled(false);
            status.setText("Сервер аккаунтов ещё не подключён. Для первого входа понадобится интернет. Офлайн-игра доступна без аккаунта.");
        } else showSession();
        setContentView(scroll);
    }
    private void authenticate(boolean create) {
        final String username = nameField.getText().toString().trim();
        final String password = passwordField.getText().toString();
        try { UsernameRules.normalize(username); }
        catch (IllegalArgumentException error) { status.setText(error.getMessage()); return; }
        if (password.length() < 8) { status.setText("Пароль должен содержать не менее 8 символов."); return; }
        setBusy(true);
        status.setText(create ? "Создаём аккаунт..." : "Выполняем вход...");
        worker.execute(() -> {
            try {
                AuthClient.Result result = create ? AuthClient.register(this, username, password)
                        : AuthClient.signIn(this, username, password);
                runOnUiThread(() -> {
                    setBusy(false); status.setText(result.message); passwordField.setText("");
                    if (result.signedIn) showSession();
                });
            } catch (Exception error) {
                String message = error.getMessage() == null ? "Не удалось связаться с сервером." : error.getMessage();
                runOnUiThread(() -> { setBusy(false); status.setText(message); });
            }
        });
    }
    private void showSession() {
        try {
            AuthSessionStore.Session session = AuthSessionStore.load(this);
            if (session == null) status.setText("Войди или создай аккаунт. Одно имя пользователя и пароль работают в Lite и Full.");
            else {
                status.setText("Сессия сохранена на устройстве. ID игрока: " + session.userId.substring(0, 8)
                        + "… Для сетевых матчей подключись к интернету. Профиль общий для Lite и Full.");
                signOut.setEnabled(true);
                refresh.setEnabled(AuthClient.isConfigured());
            }
        } catch (Exception error) {
            AuthSessionStore.clear(this);
            status.setText("Сохранённая сессия повреждена. Войди снова.");
        }
    }
    private void refreshSession() {
        setBusy(true);
        status.setText("Проверяем аккаунт через интернет...");
        worker.execute(() -> {
            try {
                AuthClient.Result result = AuthClient.refreshSession(this);
                runOnUiThread(() -> { setBusy(false); status.setText(result.message); });
            } catch (Exception error) {
                String message = error.getMessage() == null ? "Не удалось обновить сессию." : error.getMessage();
                runOnUiThread(() -> { setBusy(false); status.setText(message); });
            }
        });
    }
    private void signOut() {
        setBusy(true);
        worker.execute(() -> {
            try {
                AuthClient.signOut(this);
                runOnUiThread(() -> { setBusy(false); status.setText("Выполнен выход. Офлайн-игра доступна."); });
            } catch (Exception error) {
                runOnUiThread(() -> { setBusy(false); status.setText("Локальная сессия очищена. Для выхода на сервере проверь интернет."); });
            }
        });
    }
    private void setBusy(boolean busy) {
        boolean enabled = !busy && AuthClient.isConfigured();
        signIn.setEnabled(enabled); register.setEnabled(enabled); signOut.setEnabled(enabled);
        if (refresh != null) refresh.setEnabled(enabled);
    }
    private void setAuthEnabled(boolean enabled) {
        signIn.setEnabled(enabled); register.setEnabled(enabled); signOut.setEnabled(enabled);
        if (refresh != null) refresh.setEnabled(false);
    }
    private EditText field(String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true); edit.setHint(hint); edit.setTextColor(Color.WHITE);
        edit.setHintTextColor(Color.LTGRAY); edit.setInputType(inputType);
        edit.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(52));
        params.topMargin = dp(12); edit.setLayoutParams(params); return edit;
    }
    private Button button(String text) {
        Button button = new Button(this); button.setText(text); button.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.topMargin = dp(8); button.setLayoutParams(params); return button;
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size);
        view.setTextColor(color); view.setGravity(Gravity.CENTER);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }
    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }
}
