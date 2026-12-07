package com.commandtimer;

import com.commandtimer.MusicClient.Track;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

public class ConcertScreen extends Screen {
    private static final String[] PLAY = {"X....", "XX...", "XXX..", "XXXX.", "XXXXX", "XXXX.", "XXX..", "XX...", "X...."};
    private static final String[] STOP = {"XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX"};
    private static final String[] NEXT = {
            "X.....XX", "XX....XX", "XXX...XX", "XXXX..XX", "XXXXX.XX", "XXXX..XX", "XXX...XX", "XX....XX", "X.....XX"};
    private static final String[] PREV = {
            "XX.....X", "XX....XX", "XX...XXX", "XX..XXXX", "XX.XXXXX", "XX..XXXX", "XX...XXX", "XX....XX", "XX.....X"};

    private final float[] bars = new float[80];
    private final float[] peaks = new float[80];
    private float pulse;
    private float lyricPos = -1f;
    private ButtonWidget prevBtn;
    private ButtonWidget playBtn;
    private ButtonWidget nextBtn;
    private ButtonWidget closeBtn;
    private ButtonWidget playerBtn;

    public ConcertScreen() {
        super(Text.literal("Концерт"));
    }

    private int cover() {
        return Math.max(56, Math.min(110, this.height - 150));
    }

    private ButtonWidget hit(int x, int y, int w, int h, Runnable action) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> action.run())
                .dimensions(x, y, w, h).build();
        b.setAlpha(0f);
        this.addDrawableChild(b);
        return b;
    }

    @Override
    protected void init() {
        int s = cover();
        int cy = 16 + s + 40;
        prevBtn = hit(18, cy, 28, 24, () -> MusicClient.prev(this.client));
        playBtn = hit(54, cy - 2, 32, 28, () -> MusicClient.toggle(this.client));
        nextBtn = hit(94, cy, 28, 24, () -> MusicClient.next(this.client));
        closeBtn = hit(this.width - 58, 8, 50, 16, this::close);
        playerBtn = hit(this.width - 116, 8, 54, 16, () -> this.client.setScreen(new MusicScreen()));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int h = this.height;
        for (int i = 0; i < h; i += 3) {
            ctx.fill(0, i, this.width, i + 3, MusicHud.lerp(0xFF120826, 0xFF2B1155, i / (float) h));
        }
        int glow = (int) (pulse * 46);
        if (glow > 2) {
            ctx.fill(0, h / 2, this.width, h, (glow << 24) | 0xFF4FA8);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        TextRenderer font = this.textRenderer;
        Track t = MusicClient.current;
        boolean playing = MusicClient.playing && t != null;
        long ms = MusicClient.elapsed * 50;
        double time = System.currentTimeMillis() / 1000.0;
        int w = this.width;
        int h = this.height;

        MusicViz.ensure(t);
        float[] lev = playing ? MusicViz.levels(t, ms) : new float[MusicViz.BANDS];
        boolean fake = playing && !MusicViz.ready(t);
        if (fake) {
            for (int b = 0; b < lev.length; b++) {
                lev[b] = (float) (0.25 + 0.2 * Math.sin(time * 3 + b * 1.3));
            }
        }
        float bass = Math.max(lev[0], lev[1]);
        pulse += (bass - pulse) * (bass > pulse ? 0.6f : 0.12f);

        drawBars(ctx, lev, w, h, time);
        drawLeft(ctx, font, t, playing, ms);
        drawLyrics(ctx, font, t, ms, w, h);

        if (fake) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Анализирую ритм трека..."), w / 2, h - 62, 0xFFFFC857);
        }
        pill(ctx, playerBtn, "Плеер");
        pill(ctx, closeBtn, "Закрыть");
    }

    private void drawBars(DrawContext ctx, float[] lev, int w, int h, double time) {
        int n = Math.max(24, Math.min(bars.length, (w - 24) / 6));
        int maxH = 44;
        int base = h - 8;
        int x0 = (w - n * 6) / 2;
        for (int i = 0; i < n; i++) {
            float p = n == 1 ? 0 : i / (float) (n - 1) * (MusicViz.BANDS - 1);
            int lo = (int) p;
            int hi = Math.min(MusicViz.BANDS - 1, lo + 1);
            float target = lev[lo] + (lev[hi] - lev[lo]) * (p - lo);
            target *= 0.8f + 0.2f * (float) Math.sin(time * 2.5 + i * 0.9);
            bars[i] += (target - bars[i]) * (target > bars[i] ? 0.5f : 0.14f);
            peaks[i] = Math.max(bars[i], peaks[i] - 0.012f);
            int bh = Math.max(2, (int) (bars[i] * maxH));
            int col = MusicHud.lerp(0xFFA77BFF, 0xFFFF7EC8, i / (float) n);
            int x = x0 + i * 6;
            ctx.fill(x, base - bh, x + 4, base, col);
            int ph = (int) (peaks[i] * maxH) + 3;
            ctx.fill(x, base - ph, x + 4, base - ph + 1, 0xFFFFFFFF);
        }
    }

    private void drawLeft(DrawContext ctx, TextRenderer font, Track t, boolean playing, long ms) {
        int s = cover();
        int x = 18;
        int y = 16;
        int g = 2 + (int) (pulse * 7);
        ctx.fill(x - g, y - g, x + s + g, y + s + g, ((int) (30 + pulse * 90) << 24) | 0xFF7EC8);
        MusicHud.cover(ctx, t, x, y, s);
        MusicHud.outline(ctx, x - 1, y - 1, x + s + 1, y + s + 1, 0xFFC9A8FF);

        String title = t == null ? "Ничего не играет" : t.title;
        ctx.drawTextWithShadow(font, font.trimToWidth(title, s + 40), x, y + s + 8, 0xFFFFFFFF);
        String time = MusicClient.formatMs(ms) + (t != null && t.ms > 0 ? " / " + MusicClient.formatMs(t.ms) : "");
        ctx.drawTextWithShadow(font, t == null ? "Открой «Музыку» и выбери трек" : time, x, y + s + 20, 0xFFC9A8FF);

        int by = y + s + 32;
        int bw = s + 20;
        ctx.fill(x, by, x + bw, by + 3, 0xFF2A1F45);
        float ratio = t != null && t.ms > 0 ? Math.min(1f, ms / (float) t.ms) : 0f;
        int fw = (int) (bw * ratio);
        for (int i = 0; i < fw; i++) {
            ctx.fill(x + i, by, x + i + 1, by + 3, MusicHud.lerp(0xFFA77BFF, 0xFFFF7EC8, i / (float) bw));
        }

        ctrl(ctx, prevBtn, PREV, false);
        ctrl(ctx, nextBtn, NEXT, false);
        ctrl(ctx, playBtn, playing ? STOP : PLAY, true);
    }

    private void drawLyrics(DrawContext ctx, TextRenderer font, Track t, long ms, int w, int h) {
        int lx = 18 + cover() + 30;
        int lw = w - lx - 16;
        int cy = (h - 56) / 2;
        if (lw < 60) {
            return;
        }
        List<Lyrics.Line> lines = Lyrics.forTrack(t);
        if (t == null) {
            return;
        }
        if (lines == null || lines.isEmpty()) {
            ctx.drawTextWithShadow(font, "Текста нет", lx, cy - 8, 0xFFC9A8FF);
            ctx.drawTextWithShadow(font, font.trimToWidth("Положи файл «" + t.title + ".lrc» в папку music", lw),
                    lx, cy + 6, 0xFF8A7AB0);
            return;
        }
        int idx = Lyrics.indexAt(lines, ms);
        if (lyricPos < -0.5f) {
            lyricPos = idx;
        }
        lyricPos += (idx - lyricPos) * 0.16f;

        for (int j = idx - 3; j <= idx + 4; j++) {
            if (j < 0 || j >= lines.size()) {
                continue;
            }
            float dist = Math.abs(j - lyricPos);
            int a = (int) (255 * Math.max(0f, 1f - dist * 0.36f));
            if (a < 10) {
                continue;
            }
            int y = (int) (cy + (j - lyricPos) * 20);
            String s = font.trimToWidth(lines.get(j).text, lw);
            boolean active = j == idx;
            int base = active ? 0xFFFFFF : 0xB8A6E6;
            ctx.drawTextWithShadow(font, s, lx, y, (a << 24) | base);
            if (active && !s.isEmpty()) {
                long end = j + 1 < lines.size() ? lines.get(j + 1).t : lines.get(j).t + 4000;
                long dur = Math.max(400, Math.min(7000, end - lines.get(j).t));
                float prog = Math.min(1f, (ms - lines.get(j).t) / (float) dur);
                int wp = (int) (font.getWidth(s) * prog);
                String part = font.trimToWidth(s, wp);
                if (!part.isEmpty()) {
                    ctx.drawTextWithShadow(font, part, lx, y, 0xFFFF9AD5);
                }
            }
        }
    }

    private void ctrl(DrawContext ctx, ButtonWidget b, String[] icon, boolean big) {
        if (b == null) {
            return;
        }
        boolean hov = b.isHovered();
        int col = big ? (hov ? 0xFFFF9AD5 : 0xFFFF7EC8) : (hov ? 0xFF5A38A8 : 0xFF3A2570);
        MusicHud.rounded(ctx, b.getX(), b.getY(), b.getWidth(), b.getHeight(), col);
        int cx = b.getX() + b.getWidth() / 2;
        int cy = b.getY() + b.getHeight() / 2;
        int sc = 2;
        int ox = cx - icon[0].length() * sc / 2;
        int oy = cy - icon.length * sc / 2;
        int color = big ? 0xFF1A0B2E : 0xFFFFFFFF;
        for (int i = 0; i < icon.length; i++) {
            for (int k = 0; k < icon[i].length(); k++) {
                if (icon[i].charAt(k) == 'X') {
                    ctx.fill(ox + k * sc, oy + i * sc, ox + (k + 1) * sc, oy + (i + 1) * sc, color);
                }
            }
        }
    }

    private void pill(DrawContext ctx, ButtonWidget b, String text) {
        if (b == null) {
            return;
        }
        boolean hov = b.isHovered();
        MusicHud.rounded(ctx, b.getX(), b.getY(), b.getWidth(), b.getHeight(), hov ? 0xFFC9A8FF : 0x886B54B0);
        MusicHud.rounded(ctx, b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, hov ? 0xFF3A2570 : 0xFF2A1A4E);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(text),
                b.getX() + b.getWidth() / 2, b.getY() + 4, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
             }
