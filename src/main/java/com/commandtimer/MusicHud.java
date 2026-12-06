package com.commandtimer;

import com.commandtimer.MusicClient.Track;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class MusicHud {
    private MusicHud() {
    }

    public static void render(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        Track t = MusicClient.current;
        if (t == null || !MusicClient.playing || c.options.hudHidden || c.player == null) {
            return;
        }
        long age = System.currentTimeMillis() - MusicClient.toastStart;
        boolean toast = age < 5000;
        if (!toast && !MusicClient.mini) {
            return;
        }

        TextRenderer font = c.textRenderer;
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        int cw = 172;
        int ch = 44;

        float e;
        if (age < 400) {
            float s = age / 400f;
            e = 1f - (1f - s) * (1f - s) * (1f - s);
        } else if (!MusicClient.mini && age > 4600) {
            e = Math.max(0f, (5000 - age) / 400f);
        } else {
            e = 1f;
        }
        int x = w - cw - 6 + (int) ((1f - e) * (cw + 10));
        int y = h - ch - 58;

        rounded(ctx, x, y, cw, ch, 0xFFB388FF);
        rounded(ctx, x + 1, y + 1, cw - 2, ch - 2, 0xF0160B2A);
        cover(ctx, t, x + 4, y + 4, 36);

        ctx.drawTextWithShadow(font, font.trimToWidth(t.title, cw - 78), x + 46, y + 6, 0xFFFFFFFF);
        long el = MusicClient.elapsed * 50;
        String time = MusicClient.formatMs(el) + (t.ms > 0 ? " / " + MusicClient.formatMs(t.ms) : "");
        ctx.drawTextWithShadow(font, time, x + 46, y + 18, 0xFFC9A8FF);
        bars(ctx, x + cw - 28, y + 8, 24, 16, true);

        float ratio = t.ms > 0 ? Math.min(1f, el / (float) t.ms) : 0f;
        int bx = x + 46;
        int bw = cw - 52;
        ctx.fill(bx, y + 33, bx + bw, y + 37, 0xFF2A1F45);
        int fw = (int) (bw * ratio);
        for (int i = 0; i < fw; i++) {
            ctx.fill(bx + i, y + 33, bx + i + 1, y + 37, lerp(0xFFA77BFF, 0xFFFF7EC8, i / (float) bw));
        }
    }

    public static void cover(DrawContext ctx, Track t, int x, int y, int size) {
        if (t != null && t.cover && t.cw > 0 && t.ch > 0) {
            int side = Math.min(t.cw, t.ch);
            float u = (t.cw - side) / 2f;
            float v = (t.ch - side) / 2f;
            Identifier tex = Identifier.of(MusicClient.NS, "textures/gui/cover/" + t.id + ".png");
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, size, size, side, side, t.cw, t.ch);
            return;
        }
        for (int i = 0; i < size; i++) {
            ctx.fill(x, y + i, x + size, y + i + 1, lerp(0xFF4B2E9A, 0xFFB04C9A, i / (float) size));
        }
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        ctx.drawCenteredTextWithShadow(font, Text.literal("♪"), x + size / 2, y + size / 2 - 4, 0xFFFFFFFF);
    }

    public static void bars(DrawContext ctx, int x, int y, int w, int h, boolean active) {
        int n = Math.max(1, w / 8);
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < n; i++) {
            double v = active
                    ? 0.2 + 0.8 * Math.abs(Math.sin(t * (1.6 + i * 0.37) + i * 1.3) * Math.cos(t * 0.9 + i))
                    : 0.12;
            int bh = Math.max(2, (int) (h * v));
            int bx = x + i * 8;
            int col = lerp(0xFFA77BFF, 0xFFFF7EC8, i / (float) Math.max(1, n - 1));
            ctx.fill(bx, y + h - bh, bx + 6, y + h, col);
        }
    }

    public static void rounded(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 1, y, x + w - 1, y + h, color);
        ctx.fill(x, y + 1, x + w, y + h - 1, color);
    }

    public static void outline(DrawContext c, int x1, int y1, int x2, int y2, int col) {
        c.fill(x1, y1, x2, y1 + 1, col);
        c.fill(x1, y2 - 1, x2, y2, col);
        c.fill(x1, y1, x1 + 1, y2, col);
        c.fill(x2 - 1, y1, x2, y2, col);
    }

    public static int lerp(int a, int b, float t) {
        int aa = mix((a >> 24) & 255, (b >> 24) & 255, t);
        int r = mix((a >> 16) & 255, (b >> 16) & 255, t);
        int g = mix((a >> 8) & 255, (b >> 8) & 255, t);
        int bl = mix(a & 255, b & 255, t);
        return (aa << 24) | (r << 16) | (g << 8) | bl;
    }

    private static int mix(int x, int y, float t) {
        return (int) (x + (y - x) * t);
    }
  }
