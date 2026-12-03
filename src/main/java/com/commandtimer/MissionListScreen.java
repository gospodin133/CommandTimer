package com.commandtimer;

import com.commandtimer.MissionClient.Done;
import com.commandtimer.MissionClient.Mission;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class MissionListScreen extends Screen {
    private static final int PER_PAGE = 6;

    private boolean showActive = false;
    private int page = 0;

    public MissionListScreen() {
        super(Text.literal("Миссии"));
    }

    private int total() {
        return showActive ? MissionClient.ACTIVE.size() : MissionClient.DONE.size();
    }

    private int pages() {
        return Math.max(1, (total() + PER_PAGE - 1) / PER_PAGE);
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        page = Math.max(0, Math.min(page, pages() - 1));

        this.addDrawableChild(ButtonWidget.builder(Text.literal(showActive ? "Выполненные" : "[Выполненные]"), b -> {
            showActive = false;
            page = 0;
            this.clearAndInit();
        }).dimensions(cx - 150, 24, 95, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(showActive ? "[Активные]" : "Активные"), b -> {
            showActive = true;
            page = 0;
            this.clearAndInit();
        }).dimensions(cx - 52, 24, 95, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Назад"),
                        b -> this.client.setScreen(new MissionScreen()))
                .dimensions(cx + 50, 24, 100, 20).build());

        ButtonWidget prev = ButtonWidget.builder(Text.literal("<"), b -> {
            page--;
            this.clearAndInit();
        }).dimensions(cx - 150, 176, 40, 20).build();
        prev.active = page > 0;
        this.addDrawableChild(prev);

        ButtonWidget next = ButtonWidget.builder(Text.literal(">"), b -> {
            page++;
            this.clearAndInit();
        }).dimensions(cx + 110, 176, 40, 20).build();
        next.active = page < pages() - 1;
        this.addDrawableChild(next);

        if (showActive) {
            for (int i = 0; i < PER_PAGE; i++) {
                int idx = page * PER_PAGE + i;
                if (idx >= MissionClient.ACTIVE.size()) {
                    break;
                }
                final Mission m = MissionClient.ACTIVE.get(idx);
                this.addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> {
                    MissionClient.ACTIVE.remove(m);
                    MissionClient.save();
                    this.clearAndInit();
                }).dimensions(cx + 126, 50 + i * 20, 24, 18).build());
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        TextRenderer font = this.textRenderer;

        ctx.drawCenteredTextWithShadow(font, this.title, cx, 10, 0xFFC9A8FF);
        ctx.drawCenteredTextWithShadow(font, Text.literal((page + 1) + " / " + pages()), cx, 182, 0xFFAAAAAA);

        if (total() == 0) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Здесь пока пусто"), cx, 90, 0xFFAAAAAA);
            return;
        }

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= total()) {
                break;
            }
            int y = 50 + i * 20;
            ctx.fill(cx - 150, y, cx + 150, y + 18, 0x66160B2A);

            if (showActive) {
                Mission m = MissionClient.ACTIVE.get(idx);
                String name = MissionClient.blockOf(m.blockId).getName().getString();
                ctx.drawItem(MissionClient.iconOf(m.blockId), cx - 148, y + 1);
                ctx.drawTextWithShadow(font, font.trimToWidth(name, 140), cx - 128, y + 5, 0xFFFFFFFF);
                String right = m.progress + " / " + m.target;
                ctx.drawTextWithShadow(font, right, cx + 120 - font.getWidth(right), y + 5, 0xFFFF7EC8);
            } else {
                Done d = MissionClient.DONE.get(idx);
                String name = MissionClient.blockOf(d.blockId).getName().getString() + " x" + d.target;
                ctx.drawItem(MissionClient.iconOf(d.blockId), cx - 148, y + 1);
                ctx.drawTextWithShadow(font, font.trimToWidth("★ " + name, 150), cx - 128, y + 5, 0xFFFFFFFF);
                String right = MissionClient.formatDuration(d.ticks);
                ctx.drawTextWithShadow(font, right, cx + 146 - font.getWidth(right), y + 5, 0xFF66FF99);
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
          }
