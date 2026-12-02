package com.commandtimer;

import com.commandtimer.CommandTimerClient.TimerTask;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

public final class TimerHud {
    private static final int MAX_CARDS = 6;
    private static final int WIDTH = 120;
    private static final int HEIGHT = 26;
    private static final int GAP = 4;
    private static final int MARGIN = 6;

    private static final int COLOR_ONCE = 0xFF55AAFF;
    private static final int COLOR_REPEAT = 0xFF55DD88;
    private static final int COLOR_SOON = 0xFFFFAA00;

    private TimerHud() {
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<TimerTask> tasks = CommandTimerClient.TASKS;
        if (mc.player == null || mc.options.hudHidden || tasks.isEmpty()) {
            return;
        }
        TextRenderer font = mc.textRenderer;
        int shown = Math.min(MAX_CARDS, tasks.size());

        for (int i = 0; i < shown; i++) {
            TimerTask t = tasks.get(i);
            int x = MARGIN;
            int y = MARGIN + i * (HEIGHT + GAP);

            int accent = t.ticksLeft <= 100 ? COLOR_SOON : (t.repeat ? COLOR_REPEAT : COLOR_ONCE);

            ctx.fill(x, y, x + WIDTH, y + HEIGHT, 0xAA101018);
            ctx.fill(x, y, x + 3, y + HEIGHT, accent);

            String time = CommandTimerClient.formatTime(t.ticksLeft);
            int timeWidth = font.getWidth(time);
            ctx.drawTextWithShadow(font, time, x + WIDTH - timeWidth - 5, y + 5, 0xFFFFFFFF);

            String title = font.trimToWidth(t.displayName(), WIDTH - timeWidth - 18);
            ctx.drawTextWithShadow(font, title, x + 8, y + 5, 0xFFFFFFFF);

            float ratio = Math.max(0f, Math.min(1f, t.ticksLeft / (float) Math.max(1, t.intervalTicks)));
            int barX = x + 8;
            int barW = WIDTH - 13;
            ctx.fill(barX, y + HEIGHT - 8, barX + barW, y + HEIGHT - 5, 0xFF2A2A36);
            ctx.fill(barX, y + HEIGHT - 8, barX + (int) (barW * ratio), y + HEIGHT - 5, accent);
        }

        if (tasks.size() > shown) {
            int y = MARGIN + shown * (HEIGHT + GAP);
            ctx.drawTextWithShadow(font, "и ещё " + (tasks.size() - shown), MARGIN + 2, y, 0xFFAAAAAA);
        }
    }
              }
