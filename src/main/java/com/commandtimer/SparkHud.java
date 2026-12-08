package com.commandtimer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

public final class SparkHud {
    private static final int[] BODY = {0xFFB3D9, 0xC9A8FF, 0x8FD3FF, 0xFFE08A};
    private static final String[] HEART = {".X.X.", "XXXXX", ".XXX.", "..X.."};
    private static final int DARK = 0x1A0B2E;
    private static float sb;

    private SparkHud() {
    }

    public static void render(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (!SparkClient.d.hud || c.player == null || c.options.hudHidden) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        int corner = SparkClient.d.corner;
        int x = (corner == 0 || corner == 2) ? w - 38 : 38;
        int y = corner <= 1 ? h - 46 : 50;
        long now = System.currentTimeMillis();
        draw(ctx, c.textRenderer, x, y, 2, now);
        bubble(ctx, c.textRenderer, x, y, 2, now, w, corner >= 2);
    }

    public static int hsv(float h, float s, float v) {
        float hh = h - (float) Math.floor(h);
        int i = (int) Math.floor(hh * 6f) % 6;
        float f = hh * 6f - (float) Math.floor(hh * 6f);
        float p = v * (1f - s);
        float q = v * (1f - f * s);
        float t2 = v * (1f - (1f - f) * s);
        float r;
        float g;
        float b;
        switch (i) {
            case 0:
                r = v;
                g = t2;
                b = p;
                break;
            case 1:
                r = q;
                g = v;
                b = p;
                break;
            case 2:
                r = p;
                g = v;
                b = t2;
                break;
            case 3:
                r = p;
                g = q;
                b = v;
                break;
            case 4:
                r = t2;
                g = p;
                b = v;
                break;
            default:
                r = v;
                g = p;
                b = q;
                break;
        }
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static void ell(DrawContext c, float cx, float cy, float rx, float ry, int rgb, int a) {
        int iy = Math.max(1, Math.round(ry));
        int icx = Math.round(cx);
        int icy = Math.round(cy);
        int al = Math.max(0, Math.min(255, a));
        for (int dy = -iy; dy <= iy; dy++) {
            double k = 1.0 - (dy * (double) dy) / (iy * (double) iy);
            if (k < 0) {
                continue;
            }
            int half = (int) Math.round(rx * Math.sqrt(k));
            c.fill(icx - half, icy + dy, icx + half + 1, icy + dy + 1, (al << 24) | (rgb & 0xFFFFFF));
        }
    }

    private static void tri(DrawContext c, int ax, int ay, int bw, int h, int rgb, int a) {
        for (int i = 0; i < h; i++) {
            int half = (int) (bw / 2f * (i + 1) / h);
            c.fill(ax - half, ay + i, ax + half + 1, ay + i + 1, (a << 24) | (rgb & 0xFFFFFF));
        }
    }

    private static void mouth(DrawContext c, int x, int my, int u, boolean smile) {
        int th = Math.max(1, u / 2);
        int ye = smile ? my : my + u;
        int yc = smile ? my + u : my;
        int col = 0xFF000000 | DARK;
        c.fill(x - u, yc, x + u + 1, yc + th, col);
        c.fill(x - 2 * u, ye, x - u, ye + th, col);
        c.fill(x + u + 1, ye, x + 2 * u + 1, ye + th, col);
    }

    public static void draw(DrawContext ctx, TextRenderer font, int cx, int cy, int u, long now) {
        int stage = SparkClient.stage();
        int mood = SparkClient.mood(now);
        double t = now / 1000.0;

        float bass = 0f;
        if (MusicClient.playing && MusicClient.current != null) {
            float[] lev = MusicViz.levels(MusicClient.current, MusicClient.elapsed * 50);
            bass = Math.max(lev[0], lev[1]);
        }
        sb += (bass - sb) * (bass > sb ? 0.5f : 0.1f);

        float rad = (7f + stage * 1.2f) * u;
        float bounce;
        float sway = 0f;
        float sq = 0f;
        switch (mood) {
            case SparkClient.DANCE:
                bounce = -(Math.abs((float) Math.sin(t * 6.0)) * 2.2f + sb * 4f) * u;
                sway = (float) Math.sin(t * 3.0) * 2f * u;
                sq = sb * 0.12f - 0.02f;
                break;
            case SparkClient.CHEER:
                bounce = -Math.abs((float) Math.sin(t * 10.0)) * 3.5f * u;
                sq = 0.05f * (float) Math.sin(t * 20.0);
                break;
            case SparkClient.SCARED:
                bounce = 0f;
                sway = (float) Math.sin(t * 40.0) * 0.6f * u;
                break;
            case SparkClient.SLEEP:
                bounce = (float) Math.sin(t * 1.2) * 0.8f * u;
                sq = 0.04f + 0.02f * (float) Math.sin(t * 1.2);
                break;
            case SparkClient.SAD:
                bounce = (float) Math.sin(t * 1.5) * 0.6f * u + 0.8f * u;
                sq = 0.06f;
                break;
            default:
                bounce = (float) Math.sin(t * 2.6) * 1.2f * u;
                break;
        }
        if (now < SparkClient.flinchUntil) {
            sq = -0.16f;
            sway += (float) Math.sin(t * 50.0) * u;
        }

        int body = stage >= 4 ? hsv((float) ((t * 0.08) % 1.0), 0.45f, 1f) : BODY[stage];
        int rgb = body & 0xFFFFFF;
        float x = cx + sway;
        float y = cy + bounce;
        float rx = rad * (1f + sq);
        float ry = rad * (1f - sq);

        int glow = mood == SparkClient.DANCE ? (int) (14 + sb * 40) : 10;
        for (int k = 3; k >= 0; k--) {
            ell(ctx, x, y, rad * (1.5f + k * 0.4f), rad * (1.35f + k * 0.36f), rgb, glow);
        }

        if (stage >= 2) {
            for (int i = 0; i < 4; i++) {
                float a = (float) Math.sin(t * 2.2 - i * 0.6) * 0.5f;
                float tx = x - rad * 1.0f - i * 1.4f * u;
                float ty = y + rad * 0.3f - i * 1.4f * u + a * 3f * u;
                ell(ctx, tx, ty, (3.2f - i * 0.5f) * u, (2.4f - i * 0.4f) * u, rgb, 210 - i * 30);
            }
        }
        if (stage >= 1) {
            int eh = 5 * u;
            int ax = Math.round(rx * 0.6f);
            int ay = Math.round(y - ry * 0.95f - eh * 0.5f);
            tri(ctx, Math.round(x) - ax, ay, 4 * u, eh, rgb, 255);
            tri(ctx, Math.round(x) + ax, ay, 4 * u, eh, rgb, 255);
            tri(ctx, Math.round(x) - ax, ay + u, 2 * u, eh - u, 0xFF6B9E, 200);
            tri(ctx, Math.round(x) + ax, ay + u, 2 * u, eh - u, 0xFF6B9E, 200);
        }

        ell(ctx, x, y, rx, ry, rgb, 255);
        ell(ctx, x, y + ry * 0.25f, rx * 0.7f, ry * 0.6f, 0xFFFFFF, 90);
        ell(ctx, x, y + ry * 0.62f, rx * 0.8f, ry * 0.3f, 0x000000, 35);
        ell(ctx, x - rx * 0.55f, y + ry * 0.25f, u * 1.3f, u * 0.9f, 0xFF6B9E, 150);
        ell(ctx, x + rx * 0.55f, y + ry * 0.25f, u * 1.3f, u * 0.9f, 0xFF6B9E, 150);

        int exL = Math.round(x - rx * 0.38f);
        int exR = Math.round(x + rx * 0.38f);
        int ey = Math.round(y - ry * 0.08f);
        int th = Math.max(1, u / 2);
        int dark = 0xFF000000 | DARK;
        boolean blink = (t % 4.3) < 0.14;
        for (int side = 0; side < 2; side++) {
            int ex = side == 0 ? exL : exR;
            if (mood == SparkClient.SLEEP || blink) {
                ctx.fill(ex - u, ey, ex + u + 1, ey + th, dark);
            } else if (mood == SparkClient.CHEER) {
                ctx.fill(ex - u, ey - u / 2, ex + u + 1, ey - u / 2 + th, dark);
                ctx.fill(ex - u, ey, ex - u + th, ey + u, dark);
                ctx.fill(ex + u - th + 1, ey, ex + u + 1, ey + u, dark);
            } else if (mood == SparkClient.SCARED) {
                ell(ctx, ex, ey, 1.6f * u, 2f * u, 0xFFFFFF, 255);
                ell(ctx, ex, ey, 0.6f * u, 0.9f * u, DARK, 255);
            } else {
                ell(ctx, ex, ey, u, 1.5f * u, DARK, 255);
                int hl = Math.max(1, u / 2 + 1);
                ctx.fill(ex - hl, ey - u - 1, ex, ey - u - 1 + hl, 0xFFFFFFFF);
                if (mood == SparkClient.SAD && side == 1) {
                    ctx.fill(ex + u, ey + 2 * u, ex + u + th, ey + 4 * u, 0xCC6BC5FF);
                }
            }
        }

        int my = Math.round(y + ry * 0.38f);
        if (mood == SparkClient.DANCE || mood == SparkClient.CHEER) {
            ell(ctx, x, my + u / 2f, 1.3f * u, 1.3f * u, DARK, 255);
            ell(ctx, x, my + u, 0.8f * u, 0.6f * u, 0xFF6B9E, 255);
        } else if (mood == SparkClient.SCARED) {
            for (int i = -1; i <= 1; i++) {
                int mx = Math.round(x + i * u);
                ctx.fill(mx, my + ((i & 1) == 0 ? 0 : u / 2), mx + u, my + ((i & 1) == 0 ? 0 : u / 2) + th, dark);
            }
        } else if (mood == SparkClient.SLEEP) {
            ell(ctx, x, my, 0.6f * u, 0.6f * u, DARK, 255);
            int off = (int) ((t * 6) % 10);
            ctx.drawTextWithShadow(font, "z", Math.round(x + rx) - 2 + off, Math.round(y - ry) - 4 - off, 0xCCFFFFFF);
            ctx.drawTextWithShadow(font, "Z", Math.round(x + rx) + 4 + off / 2, Math.round(y - ry) - 14 - off / 2, 0x99FFFFFF);
        } else {
            mouth(ctx, Math.round(x), my, u, mood != SparkClient.SAD);
        }

        if (stage >= 3) {
            int hy = Math.round(y - ry - 3f * u);
            int dot = Math.max(1, u / 2);
            for (int a = 0; a < 360; a += 15) {
                double r = Math.toRadians(a);
                int hx = Math.round((float) (x + Math.cos(r) * rad * 0.55f));
                int hz = Math.round((float) (hy + Math.sin(r) * rad * 0.16f));
                ctx.fill(hx, hz, hx + dot, hz + dot, 0xFFFFE08A);
            }
        }
        if (stage >= 2) {
            for (int i = 0; i < 3; i++) {
                double ang = t * 1.5 + i * 2.09;
                int sx = Math.round((float) (x + Math.cos(ang) * rad * 1.6f));
                int sy = Math.round((float) (y + Math.sin(ang) * rad * 1.1f));
                int a = (int) (120 + 120 * Math.sin(t * 4 + i));
                ctx.fill(sx - 1, sy, sx + 2, sy + 1, (a << 24) | 0xFFFFFF);
                ctx.fill(sx, sy - 1, sx + 1, sy + 2, (a << 24) | 0xFFFFFF);
            }
        }

        int ps = Math.max(1, u / 2 + 1);
        for (float[] p : SparkClient.FX) {
            int px = Math.round(cx + p[0] * u);
            int py = Math.round(cy + p[1] * u);
            int a = Math.min(255, (int) (p[4] * 8));
            if (a < 8) {
                continue;
            }
            int col = (int) p[6] & 0xFFFFFF;
            if (p[5] < 0.5f) {
                ctx.fill(px, py, px + u + 1, py + u / 2 + 1, (a << 24) | col);
            } else {
                for (int r = 0; r < HEART.length; r++) {
                    for (int k = 0; k < HEART[r].length(); k++) {
                        if (HEART[r].charAt(k) == 'X') {
                            ctx.fill(px + k * ps, py + r * ps, px + (k + 1) * ps, py + (r + 1) * ps, (a << 24) | col);
                        }
                    }
                }
            }
        }
    }

    public static void bubble(DrawContext ctx, TextRenderer font, int cx, int cy, int u, long now, int w, boolean below) {
        if (now >= SparkClient.bubbleUntil || SparkClient.bubble.isEmpty()) {
            return;
        }
        long left = SparkClient.bubbleUntil - now;
        float f = left < 400 ? left / 400f : 1f;
        int a = (int) (255 * f);
        if (a < 8) {
            return;
        }
        String s = font.trimToWidth(SparkClient.bubble, 170);
        int bw = font.getWidth(s) + 12;
        int bh = 16;
        int r = (int) ((7f + SparkClient.stage() * 1.2f) * u);
        int bx = Math.max(4, Math.min(cx - bw / 2, w - bw - 4));
        int by = below ? cy + r + 10 : cy - r - 30;
        MusicHud.rounded(ctx, bx, by, bw, bh, (a << 24) | 0xB388FF);
        MusicHud.rounded(ctx, bx + 1, by + 1, bw - 2, bh - 2, ((a * 9 / 10) << 24) | 0x140A30);
        int tx = Math.max(bx + 4, Math.min(cx, bx + bw - 6));
        int ty = below ? by - 1 : by + bh;
        int dir = below ? -1 : 1;
        for (int i = 0; i < 3; i++) {
            ctx.fill(tx - 2 + i, ty + dir * i - (below ? 0 : 0), tx + 3 - i, ty + dir * i + 1, (a << 24) | 0xB388FF);
        }
        ctx.drawTextWithShadow(font, s, bx + 6, by + 4, (a << 24) | 0xFFFFFF);
    }
                            }
