package com.commandtimer;

import com.commandtimer.MissionClient.Mission;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

public final class MissionHud {
    private static final int W = 150;
    private static final int H = 34;
    private static final int GAP = 4;
    private static final int MARGIN = 6;
    private static final int MAX_CARDS = 5;

    private static final int BG = 0xC0160B2A;
    private static final int BORDER = 0x99B388FF;
    private static final int BAR_BG = 0xFF2A1F45;
    private static final int PURPLE = 0xA77BFF;
    private static final int PINK = 0xFF7EC8;
    private static final int GREEN = 0x66FF99;

    private MissionHud() {
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) {
            return;
        }
        long now = System.currentTimeMillis();
        drawPanel(ctx, mc, now);
        drawBanner(ctx, mc, now);
    }

    private static void drawPanel(DrawContext ctx, MinecraftClient mc, long now) {
        List<Mission> list = MissionClient.ACTIVE;
        if (list.isEmpty()) {
            return;
        }
        TextRenderer font = mc.textRenderer;
        int timers = CommandTimerClient.TASKS.size();
        int y0 = MARGIN + Math.min(6, timers) * 30 + (timers > 6 ? 12 : 0) + (timers > 0 ? 6 : 0);
        int shown = Math.min(MAX_CARDS, list.size());

        for (int i = 0; i < shown; i++) {
            Mission m = list.get(i);
            float t = Math.min(1f, (now - m.born) / 450f);
            float e = 1f - (1f - t) * (1f - t) * (1f - t);
            int x = MARGIN - (int) ((W + MARGIN) * (1f - e));
            int y = y0 + i * (H + GAP);

            float goal = Math.min(1f, m.progress / (float) Math.max(1, m.target));
            m.shown += (goal - m.shown) * 0.12f;
            int accent = lerp(PURPLE, PINK, m.shown);

            ctx.fill(x, y, x + W, y + H, BG);
            outline(ctx, x, y, x + W, y + H, BORDER);
            ctx.fill(x, y + 1, x + 3, y + H - 1, accent);

            ctx.drawItem(MissionClient.iconOf(m.blockId), x + 8, y + 4);

            String count = m.progress + " / " + m.target;
            int countW = font.getWidth(count);
            String name = font.trimToWidth(MissionClient.blockOf(m.blockId).getName().getString(), W - 34 - countW - 8);
            ctx.drawTextWithShadow(font, name, x + 28, y + 6, 0xFFFFFFFF);
            ctx.drawTextWithShadow(font, count, x + W - 6 - countW, y + 6, accent);

            int barX = x + 8;
            int barY = y + H - 10;
            int barW = W - 14;
            ctx.fill(barX, barY, barX + barW, barY + 4, BAR_BG);
            ctx.fill(barX, barY, barX + (int) (barW * m.shown), barY + 4, accent);

            long since = now - m.hit;
            if (since >= 0 && since < 300) {
                int a = (int) (80 * (1f - since / 300f));
                ctx.fill(x, y, x + W, y + H, (a << 24) | 0xFFFFFF);
            }
        }

        if (list.size() > shown) {
            int y = y0 + shown * (H + GAP);
            ctx.drawTextWithShadow(font, "и ещё " + (list.size() - shown), MARGIN + 2, y, 0xFFAAAAAA);
        }
    }

    private static void drawBanner(DrawContext ctx, MinecraftClient mc, long now) {
        if (MissionClient.bannerName == null) {
            return;
        }
        long age = now - MissionClient.bannerStart;
        if (age > 3800) {
            MissionClient.bannerName = null;
            return;
        }
        float f = age < 300 ? age / 300f : (age > 3200 ? 1f - (age - 3200) / 600f : 1f);
        int a = (int) (255 * Math.max(0f, Math.min(1f, f)));
        if (a < 8) {
            return;
        }
        TextRenderer font = mc.textRenderer;
        int cx = ctx.getScaledWindowWidth() / 2;
        int y = 40 - (int) (12 * (1f - Math.min(1f, age / 300f)));

        ctx.fill(cx - 95, y, cx + 95, y + 40, ((a * 3 / 4) << 24) | 0x160B2A);
        ctx.fill(cx - 95, y, cx + 95, y + 2, (a << 24) | GREEN);
        ctx.drawItem(MissionClient.bannerStack, cx - 85, y + 12);
        ctx.drawCenteredTextWithShadow(font, Text.literal("Выполнено").formatted(Formatting.BOLD), cx + 10, y + 8, (a << 24) | GREEN);
        String nm = font.trimToWidth(MissionClient.bannerName, 140);
        ctx.drawCenteredTextWithShadow(font, Text.literal(nm), cx + 10, y + 24, (a << 24) | 0xFFFFFF);
    }

    private static void outline(DrawContext c, int x1, int y1, int x2, int y2, int col) {
        c.fill(x1, y1, x2, y1 + 1, col);
        c.fill(x1, y2 - 1, x2, y2, col);
        c.fill(x1, y1, x1 + 1, y2, col);
        c.fill(x2 - 1, y1, x2, y2, col);
    }

    private static int lerp(int a, int b, float t) {
        int r = mix((a >> 16) & 255, (b >> 16) & 255, t);
        int g = mix((a >> 8) & 255, (b >> 8) & 255, t);
        int bl = mix(a & 255, b & 255, t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int mix(int x, int y, float t) {
        return (int) (x + (y - x) * t);
    }
                                                                 }
