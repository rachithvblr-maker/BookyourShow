package com.newyear.countdown;

import android.content.Context;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Locale;
import java.util.Random;

/** Intro, live countdown and midnight celebration, all drawn on one canvas. */
class ShowView extends View {
    private static final int INTRO = 0, COUNT = 1, PARTY = 2;
    private static final long INTRO_MS = 8000;
    private static final int GOLD = 0xFFFFD36E, PINK = 0xFFFF5FA2, CYAN = 0xFF6EE7FF, CREAM = 0xFFFFF4D6;
    private static final int[] COLORS = {GOLD, PINK, CYAN, 0xFF9B7BFF, 0xFF7CFF9B, 0xFFFF8A4C, CREAM};

    private static final class Spark {
        float x, y, vx, vy, life, max, size, drag, gravity;
        int color;
    }

    private static final class Rocket {
        float x, y, vy, burstY;
        int color;
    }

    private static final class Flake {
        float x, y, vx, vy, spin, angle;
        int color;
    }

    private final Sounds sounds;
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final ArrayList<Spark> sparks = new ArrayList<>();
    private final ArrayList<Rocket> rockets = new ArrayList<>();
    private final ArrayList<Flake> flakes = new ArrayList<>();
    private final float[][] stars = new float[220][4];
    private final float[][] towers = new float[18][2];
    private final RectF testButton = new RectF(), alarmButton = new RectF(), nextButton = new RectF();
    Runnable onAlarmTest = () -> {};

    private int mode = COUNT;
    private boolean running;
    private long offset;          // non-zero only while testing midnight
    private long target;
    private long realTarget;      // the true midnight, kept while testing
    private long modeStart, lastFrame, nextRocket;
    private long lastSecond = -1;
    private int partyYear;
    private boolean dismissed;
    private float w, h, flash, shake;
    private Shader sky;

    ShowView(Context c, Sounds s) {
        super(c);
        sounds = s;
        text.setTextAlign(Paint.Align.CENTER);
        glow.setBlendMode(BlendMode.PLUS);
        glow.setStrokeCap(Paint.Cap.ROUND);
        Random r = new Random(7);
        for (float[] st : stars) {
            st[0] = r.nextFloat();
            st[1] = r.nextFloat();
            st[2] = .5f + r.nextFloat() * 1.8f;
            st[3] = r.nextFloat() * 6.28f;
        }
        for (float[] t : towers) {
            t[0] = .04f + r.nextFloat() * .11f;
            t[1] = r.nextFloat();
        }
        target = NewYear.next(now());
    }

    long now() { return System.currentTimeMillis() + offset; }

    void start(boolean withIntro) { start(withIntro, 0); }

    /** {@code alarm} is the time the waking alarm was set for, or 0. A test alarm is not on 1 January. */
    void start(boolean withIntro, long alarm) {
        offset = 0;
        long real = System.currentTimeMillis();
        target = NewYear.next(real);
        if (alarm > 0 && !NewYear.isNewYearsDay(alarm)) {
            offset = target - alarm;
            realTarget = target;
        }
        long t = now();
        lastSecond = -1;
        sparks.clear();
        rockets.clear();
        flakes.clear();
        if (offset == 0 && NewYear.isNewYearsDay(t) && !dismissed) {
            party(NewYear.year(t));
        } else if (withIntro && target - t > 20_000) {
            mode = INTRO;
            modeStart = SystemClock.uptimeMillis();
            sounds.intro();
        } else {
            mode = COUNT;
        }
        invalidate();
    }

    void resume() {
        running = true;
        lastFrame = 0;
        // Midnight may have passed while the app was in the background.
        if (mode == COUNT && offset == 0 && NewYear.isNewYearsDay(now()) && !dismissed) {
            party(NewYear.year(now()));
        }
        if (offset == 0) target = NewYear.next(now());
        invalidate();
    }

    void pause() {
        running = false;
        if (mode == INTRO) mode = COUNT;
    }

    private void party(int year) {
        mode = PARTY;
        partyYear = year;
        modeStart = SystemClock.uptimeMillis();
        nextRocket = 0;
        flash = 1f;
        shake = 1f;
        sounds.midnight();
        for (int i = 0; i < 5; i++) burst(w * (.15f + .7f * random.nextFloat()),
                h * (.12f + .3f * random.nextFloat()), pick(), i);
        for (int i = 0; i < 170; i++) flakes.add(flake(true));
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    @Override
    protected void onSizeChanged(int width, int height, int ow, int oh) {
        w = width;
        h = height;
        sky = new LinearGradient(0, 0, 0, h,
                new int[]{0xFF02030F, 0xFF120A35, 0xFF3A1552}, new float[]{0, .6f, 1}, Shader.TileMode.CLAMP);
        // The first party can start before the view has a size.
        if (mode == PARTY) {
            sparks.clear();
            flakes.clear();
            for (int i = 0; i < 170; i++) flakes.add(flake(true));
        }
    }

    private int pick() { return COLORS[random.nextInt(COLORS.length)]; }

    private Flake flake(boolean anywhere) {
        Flake f = new Flake();
        f.x = random.nextFloat() * w;
        f.y = anywhere ? -random.nextFloat() * h : -20;
        f.vx = (random.nextFloat() - .5f) * w * .08f;
        f.vy = h * (.08f + random.nextFloat() * .14f);
        f.spin = 2 + random.nextFloat() * 6;
        f.angle = random.nextFloat() * 6.28f;
        f.color = pick();
        return f;
    }

    private void burst(float x, float y, int color, int style) {
        int n = style % 3 == 1 ? 70 : 130;
        float speed = w * (.35f + random.nextFloat() * .25f);
        for (int i = 0; i < n && sparks.size() < 1600; i++) {
            Spark s = new Spark();
            double a = style % 3 == 1 ? i * Math.PI * 2 / n : random.nextDouble() * Math.PI * 2;
            float v = style % 3 == 1 ? speed : speed * (float) Math.sqrt(random.nextFloat());
            s.x = x;
            s.y = y;
            s.vx = (float) Math.cos(a) * v;
            s.vy = (float) Math.sin(a) * v;
            s.max = s.life = (style % 3 == 2 ? 2.2f : 1.3f) + random.nextFloat() * .6f;
            s.drag = style % 3 == 2 ? 1.1f : 1.7f;
            s.gravity = h * (style % 3 == 2 ? .11f : .06f);
            s.size = w * .007f;
            s.color = style % 3 == 2 ? GOLD : (i % 7 == 0 ? CREAM : color);
            sparks.add(s);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long up = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(.05f, (up - lastFrame) / 1000f);
        lastFrame = up;
        // A preview must never swallow the real midnight.
        if (offset != 0 && System.currentTimeMillis() >= realTarget - 15_000) {
            offset = 0;
            target = realTarget;
            mode = COUNT;
            lastSecond = -1;
            sounds.stopMusic();
        }
        long t = now();

        if (mode != PARTY && t >= target) {
            int year = NewYear.year(target);
            target = NewYear.next(t);
            dismissed = false;
            party(year);
        }

        paint.setShader(sky);
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        canvas.save();
        if (shake > 0) {
            canvas.translate((random.nextFloat() - .5f) * shake * w * .05f,
                    (random.nextFloat() - .5f) * shake * w * .05f);
            shake = Math.max(0, shake - dt * 1.4f);
        }
        drawStars(canvas, up);
        if (mode == INTRO) {
            drawIntro(canvas, up - modeStart, t);
        } else {
            if (mode == PARTY) updateShow(up, dt);
            drawSkyline(canvas);
            drawFireworks(canvas, dt);
            if (mode == PARTY) drawParty(canvas, up, dt);
            else drawCountdown(canvas, t);
        }
        canvas.restore();
        if (flash > 0) {
            canvas.drawColor(Color.argb((int) (flash * 235), 255, 244, 214));
            flash = Math.max(0, flash - dt * 1.5f);
        }
        if (running) postInvalidateOnAnimation();
    }

    private void drawStars(Canvas canvas, long up) {
        for (float[] s : stars) {
            float a = .35f + .65f * (float) Math.abs(Math.sin(up / 900.0 + s[3]));
            paint.setColor(Color.argb((int) (a * 220), 255, 255, 255));
            canvas.drawCircle(s[0] * w, s[1] * h * .85f, s[2] * w / 700, paint);
        }
    }

    private void halo(Canvas canvas, float x, float y, float r, int color, int alpha) {
        glow.setShader(new RadialGradient(x, y, Math.max(1, r), (color & 0xFFFFFF) | (alpha << 24),
                color & 0xFFFFFF, Shader.TileMode.CLAMP));
        glow.setStyle(Paint.Style.FILL);
        glow.setColor(Color.WHITE);
        canvas.drawCircle(x, y, r, glow);
        glow.setShader(null);
    }

    private void label(Canvas canvas, String s, float x, float y, float size, int color, float shadow) {
        text.setTextSize(size);
        float max = w * .92f;
        float width = text.measureText(s);
        if (width > max) text.setTextSize(size * max / width);
        text.setColor(color);
        text.setShadowLayer(shadow, 0, 0, color);
        canvas.drawText(s, x, y, text);
        text.clearShadowLayer();
    }

    private void font(boolean bold) {
        text.setTypeface(Typeface.create(bold ? "sans-serif-black" : "sans-serif-light", Typeface.NORMAL));
    }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    private void fadeLine(Canvas canvas, String s, float y, float size, int color, long ms, long from, long to) {
        if (ms < from || ms > to) return;
        float in = clamp((ms - from) / 400f), out = clamp((to - ms) / 350f);
        int a = (int) (255 * Math.min(in, out));
        float scale = .92f + .12f * (ms - from) / (to - from);
        label(canvas, s, w / 2, y, size * scale, (color & 0xFFFFFF) | (a << 24), w * .03f);
    }

    /** Warp-speed stars, two title cards, then the coming year slams in. */
    private void drawIntro(Canvas canvas, long ms, long t) {
        float cx = w / 2, cy = h * .45f;
        float warp = clamp(ms / 5200f);
        for (int i = 0; i < stars.length; i++) {
            float a = stars[i][3] + i;
            float d = (float) (((ms * (.00012 + .0005 * warp * warp)) + stars[i][0]) % 1.0);
            float r = d * d * h * .8f;
            float tail = r * (.05f + .28f * warp);
            glow.setStyle(Paint.Style.STROKE);
            glow.setStrokeWidth(stars[i][2] * w / 500);
            glow.setColor(COLORS[i % COLORS.length]);
            glow.setAlpha((int) (220 * d * (ms < 5400 ? 1 : .35f)));
            canvas.drawLine(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r,
                    cx + (float) Math.cos(a) * (r - tail), cy + (float) Math.sin(a) * (r - tail), glow);
        }
        int next = NewYear.year(target);
        font(false);
        text.setLetterSpacing(.18f);
        fadeLine(canvas, (next - 1) + " IS FADING…", cy, w * .075f, CREAM, ms, 300, 2600);
        fadeLine(canvas, "A NEW CHAPTER AWAITS", cy, w * .065f, CYAN, ms, 2700, 5100);
        text.setLetterSpacing(0);
        if (ms >= 5300) {
            if (dtGuard != modeStart) {
                dtGuard = modeStart;
                flash = .8f;
                shake = .8f;
            }
            float p = clamp((ms - 5300) / 450f);
            float scale = 1 + (1 - p) * (1 - p) * 2.5f;
            halo(canvas, cx, cy, w * .75f, GOLD, 90);
            font(true);
            label(canvas, String.valueOf(next), cx, cy + w * .1f, w * .32f * scale, GOLD, w * .06f);
            font(false);
            text.setLetterSpacing(.3f);
            label(canvas, "THE COUNTDOWN", cx, cy + w * .27f, w * .06f, CREAM, w * .02f);
            text.setLetterSpacing(0);
        }
        font(false);
        label(canvas, "tap to skip", cx, h * .95f, w * .035f, 0x88FFFFFF, 0);
        if (ms > INTRO_MS) mode = COUNT;
    }

    private long dtGuard = -1;

    private void drawSkyline(Canvas canvas) {
        float x = 0;
        int i = 0;
        while (x < w) {
            float[] t = towers[i % towers.length];
            float bw = t[0] * w, top = h - h * (.05f + .11f * t[1]);
            paint.setColor(0xFF07061A);
            canvas.drawRect(x, top, x + bw - 3, h, paint);
            paint.setColor(0x99FFD36E);
            float cell = w * .018f;
            int row = 0;
            for (float y = top + cell; y < h - cell; y += cell * 1.7f, row++) {
                int col = 0;
                for (float wx = x + cell * .6f; wx < x + bw - cell * 1.4f; wx += cell * 1.5f, col++) {
                    if ((i * 31 + row * 7 + col * 13) % 5 < 2) canvas.drawRect(wx, y, wx + cell * .6f, y + cell * .8f, paint);
                }
            }
            x += bw;
            i++;
        }
    }

    private void drawCountdown(Canvas canvas, long t) {
        float cx = w / 2;
        long left = Math.max(0, target - t);
        long secs = (left + 999) / 1000;
        int year = NewYear.year(target);
        if (secs != lastSecond) {
            if (lastSecond != -1 && secs > 0) {
                if (secs <= 10) {
                    sounds.beep(secs <= 3 ? 1.26f : 1f);
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                } else if (secs <= 60) {
                    sounds.tick();
                }
            }
            lastSecond = secs;
        }
        float beat = (left % 1000) / 1000f;   // 1 just after each change, falling to 0

        if (secs <= 10) {
            int color = secs <= 3 ? PINK : GOLD;
            halo(canvas, cx, h * .45f, w * (.55f + .35f * beat), color, 130);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(w * .012f);
            paint.setColor(color);
            paint.setAlpha((int) (255 * beat));
            canvas.drawCircle(cx, h * .45f, w * (.3f + .4f * (1 - beat)), paint);
            paint.setStyle(Paint.Style.FILL);
            font(true);
            label(canvas, String.valueOf(secs), cx, h * .45f + w * .2f, w * (.52f + .14f * beat * beat), CREAM, w * .08f);
            font(false);
            label(canvas, "GET READY FOR " + year, cx, h * .73f, w * .06f, CYAN, w * .02f);
            return;
        }

        font(false);
        text.setLetterSpacing(.32f);
        label(canvas, "COUNTDOWN TO", cx, h * .13f, w * .05f, CREAM, w * .015f);
        text.setLetterSpacing(0);
        halo(canvas, cx, h * .21f, w * .55f, PINK, 70);
        font(true);
        label(canvas, String.valueOf(year), cx, h * .245f, w * .28f, GOLD, w * .05f);

        if (secs <= 60) {
            ring(canvas, cx, h * .50f, w * .3f, secs / 60f, PINK, String.valueOf(secs), "SECONDS");
        } else {
            long days = secs / 86400, hours = secs / 3600 % 24, mins = secs / 60 % 60, s = secs % 60;
            float r = w * .175f;
            ring(canvas, w * .28f, h * .40f, r, Math.min(1, days / 365f), GOLD, two(days), "DAYS");
            ring(canvas, w * .72f, h * .40f, r, hours / 24f, PINK, two(hours), "HOURS");
            ring(canvas, w * .28f, h * .59f, r, mins / 60f, CYAN, two(mins), "MINUTES");
            ring(canvas, w * .72f, h * .59f, r, s / 60f, 0xFF9B7BFF, two(s), "SECONDS");
        }

        double progress = NewYear.progress(t);
        rect.set(w * .12f, h * .715f, w * .88f, h * .715f + w * .016f);
        paint.setColor(0x33FFFFFF);
        canvas.drawRoundRect(rect, w, w, paint);
        rect.right = rect.left + rect.width() * (float) progress;
        paint.setColor(GOLD);
        canvas.drawRoundRect(rect, w, w, paint);
        font(false);
        label(canvas, String.format(Locale.US, "%.4f%% of %d complete", progress * 100, year - 1),
                cx, h * .75f, w * .036f, CREAM, 0);

        button(canvas, testButton, offset == 0 ? "▶ PREVIEW MIDNIGHT" : "✕ STOP PREVIEW", w * .28f, h * .80f);
        button(canvas, alarmButton, "⏰ TEST ALARM", w * .72f, h * .80f);
    }

    private static String two(long v) { return String.format(Locale.US, "%02d", v); }

    private void button(Canvas canvas, RectF box, String s, float x, float y) {
        box.set(x - w * .21f, y - w * .055f, x + w * .21f, y + w * .055f);
        paint.setColor(0xCC1B1040);
        canvas.drawRoundRect(box, w, w, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(w * .003f);
        paint.setColor(0x99FFD36E);
        canvas.drawRoundRect(box, w, w, paint);
        paint.setStyle(Paint.Style.FILL);
        font(true);
        label(canvas, s, x, y + w * .012f, w * .032f, CREAM, 0);
    }

    private void ring(Canvas canvas, float x, float y, float r, float part, int color, String value, String name) {
        paint.setColor(0x66100830);
        canvas.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(r * .08f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0x33FFFFFF);
        canvas.drawCircle(x, y, r, paint);
        paint.setColor(color);
        paint.setShadowLayer(r * .15f, 0, 0, color);
        rect.set(x - r, y - r, x + r, y + r);
        canvas.drawArc(rect, -90, 360 * part, false, paint);
        paint.clearShadowLayer();
        paint.setStyle(Paint.Style.FILL);
        font(true);
        label(canvas, value, x, y + r * .14f, r * .72f, CREAM, r * .08f);
        font(false);
        label(canvas, name, x, y + r * .52f, r * .17f, color, 0);
    }

    private void updateShow(long up, float dt) {
        long age = up - modeStart;
        if (up >= nextRocket && w > 0) {
            Rocket r = new Rocket();
            r.x = w * (.1f + .8f * random.nextFloat());
            r.y = h;
            r.burstY = h * (.08f + .4f * random.nextFloat());
            r.vy = -h * (.75f + .3f * random.nextFloat());
            r.color = pick();
            rockets.add(r);
            // A dense opening and then a calmer sky.
            nextRocket = up + (age < 25_000 ? 180 + random.nextInt(280) : 700 + random.nextInt(900));
        }
        Iterator<Rocket> it = rockets.iterator();
        while (it.hasNext()) {
            Rocket r = it.next();
            r.y += r.vy * dt;
            if (r.y <= r.burstY) {
                burst(r.x, r.y, r.color, random.nextInt(3));
                sounds.boom(.35f + .45f * random.nextFloat(), .8f + .5f * random.nextFloat());
                if (random.nextInt(3) == 0) sounds.crackle(.5f);
                it.remove();
            }
        }
    }

    private void drawFireworks(Canvas canvas, float dt) {
        glow.setStyle(Paint.Style.STROKE);
        for (Rocket r : rockets) {
            glow.setStrokeWidth(w * .008f);
            glow.setColor(r.color);
            canvas.drawLine(r.x, r.y, r.x, r.y + h * .035f, glow);
        }
        Iterator<Spark> it = sparks.iterator();
        while (it.hasNext()) {
            Spark s = it.next();
            s.life -= dt;
            if (s.life <= 0) {
                it.remove();
                continue;
            }
            float k = (float) Math.exp(-s.drag * dt);
            s.vx *= k;
            s.vy = s.vy * k + s.gravity * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            float a = s.life / s.max;
            glow.setColor(s.color);
            glow.setAlpha((int) (255 * Math.min(1, a * 1.6f)));
            glow.setStrokeWidth(s.size * (.5f + a));
            canvas.drawLine(s.x, s.y, s.x - s.vx * .055f, s.y - s.vy * .055f, glow);
        }
        glow.setAlpha(255);
    }

    private void drawParty(Canvas canvas, long up, float dt) {
        float cx = w / 2, age = (up - modeStart) / 1000f;
        float p = clamp(age / .9f);
        // Overshooting zoom, then a gentle pulse.
        float scale = 1 + 2.7f * (float) Math.pow(p - 1, 3) + 1.7f * (float) Math.pow(p - 1, 2);
        scale *= 1 + .025f * (float) Math.sin(age * 4);
        halo(canvas, cx, h * .42f, w * .8f, PINK, 80);
        for (Flake f : flakes) {
            f.x += (f.vx + (float) Math.sin(f.angle) * w * .03f) * dt;
            f.y += f.vy * dt;
            f.angle += f.spin * dt;
            if (f.y > h + 20) {
                f.y = -20;
                f.x = random.nextFloat() * w;
            }
            paint.setColor(f.color);
            canvas.save();
            canvas.rotate((float) Math.toDegrees(f.angle), f.x, f.y);
            float s = w * .011f;
            canvas.drawRect(f.x - s, f.y - s * .5f * Math.abs((float) Math.cos(f.angle * 2)),
                    f.x + s, f.y + s * .5f * Math.abs((float) Math.cos(f.angle * 2)), paint);
            canvas.restore();
        }
        font(true);
        label(canvas, "HAPPY", cx, h * .28f, w * .2f * scale, CREAM, w * .05f);
        label(canvas, "NEW YEAR", cx, h * .28f + w * .2f, w * .17f * scale, PINK, w * .05f);
        label(canvas, String.valueOf(partyYear), cx, h * .28f + w * .53f, w * .33f * scale, GOLD, w * .07f);
        font(false);
        label(canvas, "Wishing you joy, health and big dreams", cx, h * .28f + w * .66f, w * .045f, CREAM, w * .015f);
        if (age > 8) button(canvas, nextButton, offset != 0 ? "END PREVIEW" : "NEXT COUNTDOWN", cx, h * .80f);
        font(false);
        label(canvas, "tap the sky for more fireworks", cx, h * .86f, w * .035f, 0xAAFFFFFF, 0);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        float x = e.getX(), y = e.getY();
        if (mode == INTRO) {
            mode = COUNT;
            sounds.stopMusic();
        } else if (mode == PARTY) {
            if (SystemClock.uptimeMillis() - modeStart > 8000 && nextButton.contains(x, y)) {
                if (offset == 0) dismissed = true;
                offset = 0;
                sounds.stopMusic();
                sparks.clear();
                rockets.clear();
                flakes.clear();
                target = NewYear.next(now());
                lastSecond = -1;
                mode = COUNT;
                if (!dismissed && NewYear.isNewYearsDay(now())) party(NewYear.year(now()));
            } else {
                burst(x, y, pick(), random.nextInt(3));
                sounds.boom(.8f, 1f + random.nextFloat() * .3f);
            }
        } else if (testButton.contains(x, y) && (target - now() > 60_000 || offset != 0)) {
            if (offset == 0) {
                realTarget = target;
                offset = target - System.currentTimeMillis() - 13_000;
            } else offset = 0;
            target = NewYear.next(now());
            lastSecond = -1;
        } else if (alarmButton.contains(x, y) && offset == 0 && target - now() > 120_000) {
            onAlarmTest.run();
        }
        invalidate();
        return true;
    }
}
