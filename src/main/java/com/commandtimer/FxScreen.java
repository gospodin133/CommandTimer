package com.commandtimer;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.Supplier;

public class FxScreen extends Screen {
    public FxScreen() {
        super(Text.literal("Эффекты"));
    }

    private static String on(boolean v) {
        return v ? "вкл" : "выкл";
    }

    private void cycle(int x, int y, Supplier<String> label, Runnable action) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label.get()), b -> {
            action.run();
            FxClient.save();
            b.setMessage(Text.literal(label.get()));
        }).dimensions(x, y, 148, 20).build());
    }

    @Override
    protected void init() {
        FxClient.Data d = FxClient.cfg;
        int cx = this.width / 2;
        int l = cx - 150;
        int r = cx + 2;
        int y = 26;

        cycle(l, y, () -> "Аура: " + on(d.auraOn), () -> d.auraOn = !d.auraOn);
        cycle(r, y, () -> "Тип: " + FxClient.AURA_NAMES[d.auraType],
                () -> d.auraType = (d.auraType + 1) % FxClient.AURA_NAMES.length);
        y += 22;
        cycle(l, y, () -> "Режим: " + FxClient.MODE_NAMES[d.auraMode],
                () -> d.auraMode = (d.auraMode + 1) % FxClient.MODE_NAMES.length);
        cycle(r, y, () -> "Густота: " + d.auraDensity, () -> d.auraDensity = d.auraDensity % 5 + 1);
        y += 22;
        cycle(l, y, () -> "Экран: " + on(d.overlayOn), () -> d.overlayOn = !d.overlayOn);
        cycle(r, y, () -> "Вид: " + FxClient.OVERLAY_NAMES[d.overlayType],
                () -> d.overlayType = (d.overlayType + 1) % FxClient.OVERLAY_NAMES.length);
        y += 22;
        cycle(l, y, () -> "Кол-во: " + d.overlayAmount, () -> d.overlayAmount = d.overlayAmount % 3 + 1);
        cycle(r, y, () -> "Виньетка: " + on(d.vignetteOn), () -> d.vignetteOn = !d.vignetteOn);
        y += 22;
        cycle(l, y, () -> "Цвет: " + FxClient.VIG_NAMES[d.vigColor],
                () -> d.vigColor = (d.vigColor + 1) % FxClient.VIG_NAMES.length);
        cycle(r, y, () -> "Сила: " + d.vigStrength, () -> d.vigStrength = d.vigStrength % 3 + 1);
        y += 22;
        cycle(l, y, () -> "Пульс при HP: " + on(d.lowHp), () -> d.lowHp = !d.lowHp);
        cycle(r, y, () -> "Кино-полосы: " + on(d.cinema), () -> d.cinema = !d.cinema);
        y += 22;
        cycle(l, y, () -> "Сетка: " + on(d.grid), () -> d.grid = !d.grid);
        cycle(r, y, () -> "Зум (C): " + FxClient.ZOOMS[d.zoomLevel] + "°",
                () -> d.zoomLevel = (d.zoomLevel + 1) % FxClient.ZOOMS.length);
        y += 26;

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(l, y, 148, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(r, y, 148, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, 10, 0xFFC9A8FF);
        ctx.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Зум: держи C. Эффекты экрана скрываются вместе с интерфейсом"),
                cx, 214, 0xFF8A7AB0);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
                                       }
