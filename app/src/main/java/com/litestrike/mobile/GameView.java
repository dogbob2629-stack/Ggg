package com.litestrike.mobile;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public final class GameView extends View {
    private static final float FOV = (float) Math.toRadians(66.0);
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final int WHITE = Color.rgb(238, 245, 255);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF reusableRect = new RectF();
    private static final android.graphics.Typeface TYPEFACE_NORMAL =
            android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL);
    private static final android.graphics.Typeface TYPEFACE_BOLD =
            android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD);
    private final String[] map = {
            "1111111111",
            "1000000001",
            "1000100001",
            "1000100001",
            "1000000001",
            "1000010001",
            "1000000001",
            "1000100001",
            "1000000001",
            "1111111111"
    };
    private final List<Bot> bots = new ArrayList<>();
    private final Weapon[] weapons = {
            new Weapon("PISTOL", 28, 330, 12, 0.055f),
            new Weapon("RIFLE", 18, 115, 30, 0.075f),
            new Weapon("SNIPER", 82, 820, 5, 0.018f),
            new Weapon("SHOTGUN", 48, 620, 6, 0.17f)
    };

    private float[] depth = new float[1];
    private final int renderColumns;
    private final int frameDelayMs;
    private float playerX = 2.5f;
    private float playerY = 2.5f;
    private float playerAngle = 0f;
    private float health = 100f;
    private float joystickX;
    private float joystickY;
    private float joystickBaseX;
    private float joystickBaseY;
    private float lookLastX;
    private long lastFrameTime;
    private long nextBotUpdate;
    private int score;
    private int kills;
    private int weaponIndex;
    private int joystickPointer = -1;
    private int lookPointer = -1;
    private int firePointer = -1;
    private boolean firing;
    private boolean started;
    private boolean gameOver;
    private boolean paused;
    private String resultText = "";

    public GameView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        android.app.ActivityManager manager = (android.app.ActivityManager)
                context.getSystemService(Context.ACTIVITY_SERVICE);
        int memoryClass = manager == null ? 128 : manager.getMemoryClass();
        renderColumns = RenderProfile.maxColumns(BuildConfig.LITE_MODE, memoryClass);
        frameDelayMs = RenderProfile.frameDelayMs(BuildConfig.LITE_MODE, memoryClass);
        setFocusable(true);
        lastFrameTime = SystemClock.uptimeMillis();
    }

    public void pauseGame() {
        paused = true;
    }

    public void resumeGame() {
        paused = false;
        lastFrameTime = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        depth = new float[Math.max(1, w + 1)];
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0 || getHeight() <= 0) return;

        if (!started) {
            drawMenu(canvas);
            postInvalidateDelayed(40);
            return;
        }

        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, Math.max(0f, (now - lastFrameTime) / 1000f));
        lastFrameTime = now;

        if (!paused && !gameOver) updateGame(dt, now);

        drawWorld(canvas);
        drawBots(canvas);
        drawHud(canvas);

        if (paused) drawOverlay(canvas, "ПАУЗА", "Вернись в игру");
        if (gameOver) drawOverlay(canvas, resultText, "Нажми В МЕНЮ, чтобы начать заново");

        if (!paused) postInvalidateDelayed(frameDelayMs);
    }

    private void drawMenu(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        c.drawColor(Color.rgb(8, 14, 25));
        paint.setShader(null);
        paint.setColor(Color.rgb(14, 31, 51));
        c.drawCircle(w * 0.82f, h * 0.18f, h * 0.48f, paint);
        paint.setColor(Color.rgb(13, 23, 39));
        c.drawRect(0, h * 0.53f, w, h, paint);

        drawText(c, "LITESTRIKE", w * 0.5f, h * 0.19f, h * 0.105f, Color.rgb(65, 220, 255), true, Paint.Align.CENTER);
        drawMenuButton(c, "АККАУНТ / ВХОД", w * 0.78f, h * 0.07f, w * 0.20f, h * 0.09f);
        drawText(c, "КЛИЕНТ " + ClientProtocol.editionLabel() + " · ПРОТОКОЛ " + ClientProtocol.VERSION,
                w * 0.5f, h * 0.27f, h * 0.035f, WHITE, false, Paint.Align.CENTER);

        float bw = w * 0.24f;
        float bh = h * 0.15f;
        float gap = h * 0.035f;
        float y = h * 0.39f;
        drawMenuButton(c, "ДУЭЛЬ · 1 БОТ", w * 0.5f - bw - 12, y, bw, bh);
        drawMenuButton(c, "ТРЕНИРОВКА · 3 БОТА", w * 0.5f + 12, y, bw, bh);
        drawMenuButton(c, "АРЕНА · 5 БОТОВ", w * 0.5f - bw * 0.5f, y + bh + gap, bw, bh);
        drawMenuButton(c, "ОНЛАЙН · НАЙТИ МАТЧ",
                w * 0.30f, h * 0.745f, w * 0.40f, h * 0.075f);

        drawText(c, "ЛЕВОЙ СТОРОНОЙ — ДВИЖЕНИЕ   ·   СПРАВА — ОБЗОР", w * 0.5f, h * 0.84f, h * 0.028f, Color.LTGRAY, false, Paint.Align.CENTER);
        drawText(c, "КНОПКА ОГНЯ · ПЕРЕЗАРЯДКА · СМЕНА ОРУЖИЯ", w * 0.5f, h * 0.89f, h * 0.026f, Color.LTGRAY, false, Paint.Align.CENTER);
        drawText(c, "ПОЛНОСТЬЮ БЕЗ ИНТЕРНЕТА", w * 0.5f, h * 0.95f, h * 0.025f, Color.rgb(82, 225, 160), true, Paint.Align.CENTER);
    }

    private void drawMenuButton(Canvas c, String label, float x, float y, float w, float h) {
        paint.setColor(Color.rgb(20, 54, 75));
        reusableRect.set(x, y, x + w, y + h);
        c.drawRoundRect(reusableRect, 16, 16, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.rgb(65, 220, 255));
        reusableRect.set(x, y, x + w, y + h);
        c.drawRoundRect(reusableRect, 16, 16, paint);
        paint.setStyle(Paint.Style.FILL);
        drawText(c, label, x + w / 2f, y + h * 0.62f, h * 0.22f, WHITE, true, Paint.Align.CENTER);
    }

    private void drawWorld(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        paint.setShader(null);
        paint.setColor(Color.rgb(23, 38, 58));
        c.drawRect(0, 0, w, h * 0.5f, paint);
        paint.setColor(Color.rgb(35, 38, 42));
        c.drawRect(0, h * 0.5f, w, h, paint);

        // Lite renders fewer columns to reduce CPU use; Full uses denser rays.
        int step = Math.max(1, (w + renderColumns - 1) / renderColumns);
        for (int x = 0; x < w; x += step) {
            float camera = ((x + step * 0.5f) / (float) w - 0.5f) * FOV;
            float ray = playerAngle + camera;
            float distance = castRay(ray);
            float corrected = Math.max(0.12f, distance * (float) Math.cos(camera));
            float wallH = Math.min(h * 1.8f, h * 0.88f / corrected);
            float top = (h - wallH) * 0.5f;
            float shade = Math.max(38f, 190f - corrected * 17f);
            int r = (int) (shade * 0.45f);
            int g = (int) (shade * 0.70f);
            int b = (int) Math.min(255, shade + 25f);
            paint.setColor(Color.rgb(r, g, b));
            c.drawRect(x, top, x + step + 1, top + wallH, paint);

            if (!BuildConfig.LITE_MODE && corrected < 7f) {
                paint.setColor(Color.argb(28, 210, 235, 255));
                c.drawLine(x, top, x, top + wallH, paint);
            }

            for (int fill = x; fill < Math.min(w, x + step + 1); fill++) {
                depth[fill] = corrected;
            }
        }

        paint.setColor(Color.argb(35, 95, 140, 165));
        c.drawRect(0, h * 0.49f, w, h * 0.51f, paint);
    }

    private float castRay(float rayAngle) {
        return GridRaycaster.cast(map, playerX, playerY, rayAngle, 18f);
    }

    private void drawBots(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        for (Bot bot : bots) {
            if (!bot.alive) continue;
            float dx = bot.x - playerX;
            float dy = bot.y - playerY;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            float relative = angleDifference((float) Math.atan2(dy, dx), playerAngle);
            if (Math.abs(relative) > FOV * 0.56f || distance < 0.25f) continue;

            float screenX = (0.5f + relative / FOV) * w;
            int index = Math.max(0, Math.min(w - 1, (int) screenX));
            if (distance > depth[index] + 0.18f) continue;

            float spriteH = Math.min(h * 0.9f, h * 0.64f / distance);
            float spriteW = spriteH * 0.40f;
            float bottom = h * 0.57f + spriteH * 0.18f;
            float top = bottom - spriteH;
            float left = screenX - spriteW * 0.5f;
            float right = screenX + spriteW * 0.5f;

            paint.setColor(Color.rgb(95, 25, 34));
            reusableRect.set(left, top + spriteH * 0.30f, right, bottom);
            c.drawRoundRect(reusableRect, spriteW * 0.12f, spriteW * 0.12f, paint);
            paint.setColor(Color.rgb(210, 74, 76));
            c.drawCircle(screenX, top + spriteH * 0.18f, spriteW * 0.22f, paint);
            paint.setColor(Color.rgb(32, 38, 47));
            c.drawRect(left + spriteW * 0.12f, bottom - spriteH * 0.13f, left + spriteW * 0.38f, bottom, paint);
            c.drawRect(left + spriteW * 0.62f, bottom - spriteH * 0.13f, left + spriteW * 0.88f, bottom, paint);

            paint.setColor(Color.rgb(20, 20, 25));
            c.drawRect(left, top - 8, right, top - 3, paint);
            paint.setColor(Color.rgb(74, 230, 150));
            c.drawRect(left, top - 8, left + spriteW * Math.max(0, bot.hp / 100f), top - 3, paint);
        }
    }

    private void drawHud(Canvas c) {
        int w = getWidth();
        int h = getHeight();

        paint.setColor(Color.argb(175, 7, 13, 22));
        reusableRect.set(16, 14, w * 0.36f, 76);
        c.drawRoundRect(reusableRect, 12, 12, paint);
        drawText(c, "HP " + (int) health + "     SCORE " + score, 30, 39, 20, WHITE, true, Paint.Align.LEFT);
        drawText(c, "УБИЙСТВ: " + kills + "   ·   OFFLINE", 30, 63, 13, Color.rgb(85, 220, 165), true, Paint.Align.LEFT);

        Weapon weapon = weapons[weaponIndex];
        paint.setColor(Color.argb(180, 7, 13, 22));
        reusableRect.set(w * 0.68f, 14, w - 14, 76);
        c.drawRoundRect(reusableRect, 12, 12, paint);
        drawText(c, weapon.name, w - 28, 39, 19, Color.rgb(75, 220, 255), true, Paint.Align.RIGHT);
        drawText(c, weapon.ammo + " / " + weapon.capacity, w - 28, 63, 16, WHITE, false, Paint.Align.RIGHT);

        paint.setColor(Color.argb(220, 255, 255, 255));
        paint.setStrokeWidth(2.2f);
        c.drawLine(w * 0.5f - 12, h * 0.5f, w * 0.5f - 4, h * 0.5f, paint);
        c.drawLine(w * 0.5f + 4, h * 0.5f, w * 0.5f + 12, h * 0.5f, paint);
        c.drawLine(w * 0.5f, h * 0.5f - 12, w * 0.5f, h * 0.5f - 4, paint);
        c.drawLine(w * 0.5f, h * 0.5f + 4, w * 0.5f, h * 0.5f + 12, paint);

        float baseX = joystickPointer >= 0 ? joystickBaseX : w * 0.15f;
        float baseY = joystickPointer >= 0 ? joystickBaseY : h * 0.78f;
        paint.setColor(Color.argb(75, 210, 230, 245));
        c.drawCircle(baseX, baseY, h * 0.095f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.argb(150, 210, 230, 245));
        c.drawCircle(baseX, baseY, h * 0.095f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(150, 75, 190, 225));
        c.drawCircle(baseX + joystickX * h * 0.06f, baseY + joystickY * h * 0.06f, h * 0.035f, paint);

        drawControl(c, w * 0.87f, h * 0.76f, h * 0.105f, "ОГОНЬ", Color.rgb(185, 55, 60));
        drawControl(c, w * 0.87f, h * 0.48f, h * 0.065f, "R", Color.rgb(45, 93, 125));
        drawControl(c, w * 0.70f, h * 0.89f, h * 0.055f, "СМЕНА", Color.rgb(35, 92, 116));
        drawText(c, "ПОВОРОТ — СВАЙП СПРАВА", w * 0.53f, h - 18, 12, Color.argb(185, 235, 240, 245), false, Paint.Align.CENTER);

        paint.setColor(Color.argb(130, 5, 10, 18));
        reusableRect.set(12, h - 52, 126, h - 14);
        c.drawRoundRect(reusableRect, 9, 9, paint);
        drawText(c, "В МЕНЮ", 69, h - 27, 14, WHITE, true, Paint.Align.CENTER);
    }

    private void drawControl(Canvas c, float cx, float cy, float radius, String label, int color) {
        paint.setColor(Color.argb(175, Color.red(color), Color.green(color), Color.blue(color)));
        c.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2);
        paint.setColor(Color.argb(220, 225, 242, 255));
        c.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.FILL);
        drawText(c, label, cx, cy + 5, Math.max(12, radius * 0.28f), WHITE, true, Paint.Align.CENTER);
    }

    private void drawOverlay(Canvas c, String title, String subtitle) {
        int w = getWidth();
        int h = getHeight();
        paint.setColor(Color.argb(205, 3, 8, 15));
        c.drawRect(0, 0, w, h, paint);
        drawText(c, title, w * 0.5f, h * 0.43f, h * 0.10f, Color.rgb(75, 220, 255), true, Paint.Align.CENTER);
        drawText(c, subtitle, w * 0.5f, h * 0.54f, h * 0.035f, WHITE, false, Paint.Align.CENTER);
    }

    private void updateGame(float dt, long now) {
        float moveX = joystickX;
        float moveY = -joystickY;
        float forward = moveY * 3.0f * dt;
        float strafe = moveX * 2.6f * dt;
        float nextX = playerX + (float) Math.cos(playerAngle) * forward
                + (float) Math.cos(playerAngle + Math.PI / 2) * strafe;
        float nextY = playerY + (float) Math.sin(playerAngle) * forward
                + (float) Math.sin(playerAngle + Math.PI / 2) * strafe;
        if (!isWall(nextX, playerY)) playerX = nextX;
        if (!isWall(playerX, nextY)) playerY = nextY;

        if (firing) fire(now);
        if (now >= nextBotUpdate) {
            nextBotUpdate = now + 160;
            updateBots(now);
        }
    }

    private void updateBots(long now) {
        int living = 0;
        for (Bot bot : bots) {
            if (!bot.alive) continue;
            living++;
            float dx = playerX - bot.x;
            float dy = playerY - bot.y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance > 1.55f) {
                int botTileX = (int) Math.floor(bot.x);
                int botTileY = (int) Math.floor(bot.y);
                int playerTileX = (int) Math.floor(playerX);
                int playerTileY = (int) Math.floor(playerY);
                if (!bot.pathCalculated || bot.pathFromX != botTileX
                        || bot.pathFromY != botTileY || bot.pathTargetX != playerTileX
                        || bot.pathTargetY != playerTileY) {
                    bot.pathCalculated = true;
                    bot.pathFromX = botTileX;
                    bot.pathFromY = botTileY;
                    bot.pathTargetX = playerTileX;
                    bot.pathTargetY = playerTileY;
                    int[] nextTile = GridPathfinder.nextStep(
                            map, botTileX, botTileY, playerTileX, playerTileY);
                    bot.pathNextX = nextTile == null ? botTileX : nextTile[0];
                    bot.pathNextY = nextTile == null ? botTileY : nextTile[1];
                }
                float targetX = bot.pathNextX + 0.5f;
                float targetY = bot.pathNextY + 0.5f;
                if (botTileX == playerTileX && botTileY == playerTileY) {
                    targetX = playerX;
                    targetY = playerY;
                }
                float pathX = targetX - bot.x;
                float pathY = targetY - bot.y;
                float pathDistance = (float) Math.sqrt(pathX * pathX + pathY * pathY);
                if (pathDistance > 0.01f) {
                    float speed = BuildConfig.LITE_MODE ? 0.09f : 0.12f;
                    float step = Math.min(speed, pathDistance);
                    float nx = bot.x + pathX / pathDistance * step;
                    float ny = bot.y + pathY / pathDistance * step;
                    if (!isWall(nx, bot.y)) bot.x = nx;
                    if (!isWall(bot.x, ny)) bot.y = ny;
                }
            } else if (now - bot.lastShot > 1150) {
                bot.lastShot = now;
                health = Math.max(0, health - 5);
                if (health <= 0) {
                    gameOver = true;
                    resultText = "ПОРАЖЕНИЕ";
                }
            }
        }
        if (living == 0 && !bots.isEmpty()) {
            gameOver = true;
            resultText = "ПОБЕДА!";
        }
    }

    private void fire(long now) {
        Weapon weapon = weapons[weaponIndex];
        if (now - weapon.lastShot < weapon.cooldown || weapon.ammo <= 0) return;
        weapon.lastShot = now;
        weapon.ammo--;

        Bot target = null;
        float bestAngle = Float.MAX_VALUE;
        float bestDistance = Float.MAX_VALUE;
        for (Bot bot : bots) {
            if (!bot.alive) continue;
            float dx = bot.x - playerX;
            float dy = bot.y - playerY;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            float difference = Math.abs(angleDifference((float) Math.atan2(dy, dx), playerAngle));
            if (difference < weapon.spread && difference < bestAngle && distance < castRay(playerAngle) + 0.25f) {
                bestAngle = difference;
                bestDistance = distance;
                target = bot;
            }
        }
        if (target != null && bestDistance < 12f) {
            target.hp -= weapon.damage;
            if (target.hp <= 0) {
                target.alive = false;
                kills++;
                score += 100;
            } else {
                score += 10;
            }
        }
    }

    private void startGame(int botCount) {
        bots.clear();
        float[][] positions = {
                {7.5f, 2.5f}, {7.5f, 7.5f}, {2.5f, 7.5f},
                {6.5f, 6.5f}, {3.5f, 7.5f}
        };
        for (int i = 0; i < Math.min(botCount, positions.length); i++) {
            bots.add(new Bot(positions[i][0], positions[i][1]));
        }
        playerX = 2.5f;
        playerY = 2.5f;
        playerAngle = 0f;
        health = 100f;
        score = 0;
        kills = 0;
        weaponIndex = 0;
        for (Weapon weapon : weapons) {
            weapon.ammo = weapon.capacity;
            weapon.lastShot = 0;
        }
        gameOver = false;
        resultText = "";
        started = true;
        lastFrameTime = SystemClock.uptimeMillis();
        nextBotUpdate = lastFrameTime + 160;
        joystickX = 0;
        joystickY = 0;
        firing = false;
    }

    private void reload() {
        Weapon weapon = weapons[weaponIndex];
        weapon.ammo = weapon.capacity;
    }

    private boolean isWall(float x, float y) {
        int mx = (int) x;
        int my = (int) y;
        if (my < 0 || my >= map.length || mx < 0 || mx >= map[0].length()) return true;
        return map[my].charAt(mx) == '1';
    }

    private float angleDifference(float a, float b) {
        float value = (a - b) % TWO_PI;
        if (value > Math.PI) value -= TWO_PI;
        if (value < -Math.PI) value += TWO_PI;
        return value;
    }

    private void drawText(Canvas c, String text, float x, float y, float size, int color, boolean bold, Paint.Align align) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTypeface(bold ? TYPEFACE_BOLD : TYPEFACE_NORMAL);
        paint.setTextAlign(align);
        c.drawText(text, x, y, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        int id = event.getPointerId(index);
        float x = event.getX(index);
        float y = event.getY(index);
        float w = getWidth();
        float h = getHeight();

        if (!started) {
            if (action == MotionEvent.ACTION_UP) {
                if (x > w * 0.76f && y < h * 0.22f) {
                    getContext().startActivity(new Intent(getContext(), AccountActivity.class));
                } else if (x >= w * 0.30f && x <= w * 0.70f
                        && y >= h * 0.745f && y <= h * 0.82f) {
                    getContext().startActivity(
                            new Intent(getContext(), MatchmakingActivity.class));
                } else if (y < h * 0.58f) startGame(x < w * 0.5f ? 1 : 3);
                else if (y < h * 0.74f) startGame(5);
                invalidate();
            }
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (x < 140 && y > h - 58) {
                started = false;
                joystickX = 0;
                joystickY = 0;
                firing = false;
                invalidate();
                return true;
            }
            if (x > w * 0.78f && y > h * 0.61f) {
                firePointer = id;
                firing = true;
            } else if (x > w * 0.78f && y > h * 0.34f && y <= h * 0.61f) {
                reload();
            } else if (x > w * 0.58f && y > h * 0.78f) {
                weaponIndex = (weaponIndex + 1) % weapons.length;
            } else if (x < w * 0.43f && y > h * 0.43f) {
                joystickPointer = id;
                joystickBaseX = x;
                joystickBaseY = y;
                joystickX = 0;
                joystickY = 0;
            } else {
                lookPointer = id;
                lookLastX = x;
            }
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            for (int p = 0; p < event.getPointerCount(); p++) {
                int pointerId = event.getPointerId(p);
                float px = event.getX(p);
                if (pointerId == joystickPointer) {
                    float radius = Math.max(45f, h * 0.095f);
                    joystickX = clamp((px - joystickBaseX) / radius, -1f, 1f);
                    joystickY = clamp((event.getY(p) - joystickBaseY) / radius, -1f, 1f);
                } else if (pointerId == lookPointer) {
                    float delta = px - lookLastX;
                    playerAngle += delta * 0.008f;
                    lookLastX = px;
                }
            }
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
            if (id == joystickPointer || action == MotionEvent.ACTION_CANCEL) {
                joystickPointer = -1;
                joystickX = 0;
                joystickY = 0;
            }
            if (id == lookPointer || action == MotionEvent.ACTION_CANCEL) lookPointer = -1;
            if (id == firePointer || action == MotionEvent.ACTION_CANCEL) {
                firePointer = -1;
                firing = false;
            }
            invalidate();
            return true;
        }
        return true;
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class Bot {
        float x;
        float y;
        float hp = 100f;
        long lastShot;
        boolean alive = true;
        boolean pathCalculated;
        int pathFromX;
        int pathFromY;
        int pathTargetX;
        int pathTargetY;
        int pathNextX;
        int pathNextY;

        Bot(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    private static final class Weapon {
        final String name;
        final float damage;
        final long cooldown;
        final int capacity;
        final float spread;
        int ammo;
        long lastShot;

        Weapon(String name, float damage, long cooldown, int capacity, float spread) {
            this.name = name;
            this.damage = damage;
            this.cooldown = cooldown;
            this.capacity = capacity;
            this.spread = spread;
            this.ammo = capacity;
        }
    }
}
