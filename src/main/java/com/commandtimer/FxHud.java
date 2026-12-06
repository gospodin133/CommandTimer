package com.commandtimer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

public final class FxHud {
    private static final int N = 90;
    private static final float[] PX = new float[N];
    private static final float[] PY = new float[N];
    private static final float[] SP = new float[N];
    private static final float[] PH = new float[N];
    private static final float[] SZ = new float[N];
    private static final Random RND = new Random();
    private static boolean inited;
    private static long last;
    private static float cine;

    private FxHud() {
    }

    public static void render(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.options.hudHidden) {
            return;
        }
        FxClient.Data d = FxClient.cfg;
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        long now = System.currentTimeMillis();
        float dt = last == 0 ? 0.016f : Math.min(0.1f, (now - last) / 1000f);
        last = now;

        if (d.overlayOn) {
            overlay(ctx, d, w, h, dt, now);
        }
        boolean low = d.lowHp && c.player.isAlive() && c.player.getHealth() <= 6f;
        if (d.vignetteOn || low) {
            vignette(ctx, d, low, w, h, now);
        }
        if (d.grid) {
            ctx.fill(w / 3, 0, w / 3 + 1, h, 0x66FFFFFF);
            ctx.fill(w * 2 / 3, 0, w * 2 / 3 + 1, h, 0x66FFFFFF);
            ctx.fill(0, h / 3, w, h / 3 + 1, 0x66FFFFFF);
            ctx.fill(0, h * 2 / 3, w, h * 2 / 3 + 1, 0x66FFFFFF);
        }
        cine += ((d.cinema ? 1f : 0f) - cine) * Math.min(1f, dt * 6f);
        if (cine > 0.01f) {
            int bar = (int) (h * 0.11f * cine);
            ctx.fill(0, 0, w, bar, 0xFF000000);
            ctx.fill(0, h - bar, w, h, 0xFF000000);
        }
    }

    private static void init() {
        for (int i = 0; i < N; i++) {
            PX[i] = RND.nextFloat();
            PY[i] = RND.nextFloat();
            SP[i] = 0.05f + RND.nextFloat() * 0.09f;
            PH[i] = RND.nextFloat() * 6.28f;
            SZ[i] = RND.nextFloat() < 0.35f ? 2f : 1f;
        }
        inited = true;
    }

    private static void overlay(DrawContext ctx, FxClient.Data d, int w, int h, float dt, long now) {
        if (!inited) {
            init();
        }
        int count = 30 * Math.max(1, Math.min(3, d.overlayAmount));
        double t = now / 1000.0;
        for (int i = 0; i < count; i++) {
            if (d.overlayType != 2) {
                PY[i] += SP[i] * dt * (d.overlayType == 1 ? 0.8f : 1f);
                PX[i] += (float) (Math.sin(t * 1.3 + PH[i]) * 0.03 * dt);
                if (PY[i] > 1.05f) {
                    PY[i] = -0.05f;
                    PX[i] = RND.nextFloat();
                }
                if (PX[i] < -0.05f) {
                    PX[i] = 1.05f;
                } else if (PX[i] > 1.05f) {
                    PX[i] = -0.05f;
                }
            }
            int x = (int) (PX[i] * w);
            int y = (int) (PY[i] * h);
            int s = (int) SZ[i];
            if (d.overlayType == 0) {
                int col = (i % 2 == 0) ? 0xCCFFB7D5 : 0xCCFF8FBF;
                ctx.fill(x + s, y, x + 2 * s, y + 3 * s, col);
                ctx.fill(x, y + s, x + 3 * s, y + 2 * s, col);
            } else if (d.overlayType == 1) {
                ctx.fill(x, y, x + s + 1, y + s + 1, 0xDDFFFFFF);
            } else {
                int a = (int) (60 + 195 * (0.5 + 0.5 * Math.sin(t * (1.5 + SZ[i]) + PH[i])));
                int col = (a << 24) | 0xFFF2B8;
                ctx.fill(x, y, x + s, y + s, col);
                if (s > 1) {
                    ctx.fill(x - 1, y, x, y + s, col);
                    ctx.fill(x + s, y, x + s + 1, y + s, col);
                    ctx.fill(x, y - 1, x + s, y, col);
                    ctx.fill(x, y + s, x + s, y + s + 1, col);
                }
            }
        }
    }

    private static void vignette(DrawContext ctx, FxClient.Data d, boolean low, int w, int h, long now) {
        int base;
        switch (d.vigColor) {
            case 1:
                base = 0x000000;
                break;
            case 2:
                base = 0xA02060;
                break;
            case 3:
                base = 0x103C9A;
                break;
            default:
                base = 0x4B1F9A;
                break;
        }
        float strength = Math.max(1, Math.min(3, d.vigStrength)) * 0.22f;
        if (low) {
            base = 0xC00000;
            strength = 0.45f + 0.25f * (float) (0.5 + 0.5 * Math.sin(now / 1000.0 * 5));
        }
        int bands = 22;
        int th = Math.max(2, Math.min(w, h) / 60);
        for (int i = 0; i < bands; i++) {
            float k = 1f - i / (float) bands;
            int a = (int) (255 * strength * k * k);
            if (a < 3) {
                break;
            }
            int col = (a << 24) | base;
            int o = i * th;
            ctx.fill(o, o, w - o, o + th, col);
            ctx.fill(o, h - o - th, w - o, h - o, col);
            ctx.fill(o, o + th, o + th, h - o - th, col);
            ctx.fill(w - o - th, o + th, w - o, h - o - th, col);
        }
    }
            }
