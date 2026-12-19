package com.commandtimer;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

public class PvpScreen extends Screen {
    private static final int[] LUNGES = {0, 1, 2, 3};
    private static final int[] D1 = {1, 2, 3, 4};
    private static final int[] D2 = {2, 3, 4, 6};
    private static final int[] FALLS = {4, 5, 6, 7, 8, 10, 12};

    private boolean capturing;

    public PvpScreen() {
        super(Text.literal("ПвП"));
    }

    private static String on(boolean v) {
        return v ? "вкл" : "выкл";
    }

    private static int next(int[] arr, int cur) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == cur) {
                return arr[(i + 1) % arr.length];
            }
        }
        return arr[0];
    }

    private void cycle(int x, int y, Supplier<String> label, Runnable action) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(label.get()), b -> {
            action.run();
            PvpClient.save();
            b.setMessage(Text.literal(label.get()));
        }).dimensions(x, y, 148, 20).build());
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int l = cx - 150;
        int r = cx + 2;
        int y = 26;

        cycle(l, y, () -> "SpearSwap: " + on(PvpClient.spearOn), () -> PvpClient.spearOn = !PvpClient.spearOn);
        cycle(r, y, () -> "Мин. рывок: " + (PvpClient.minLunge == 0 ? "любой" : PvpClient.minLunge),
                () -> PvpClient.minLunge = next(LUNGES, PvpClient.minLunge));
        y += 22;
        cycle(l, y, () -> "Клик через: " + PvpClient.d1 + " т.", () -> PvpClient.d1 = next(D1, PvpClient.d1));
        cycle(r, y, () -> "Возврат через: " + PvpClient.d2 + " т.", () -> PvpClient.d2 = next(D2, PvpClient.d2));
        y += 22;
        cycle(l, y, () -> "MaceHelper: " + on(PvpClient.maceOn), () -> PvpClient.maceOn = !PvpClient.maceOn);
        cycle(r, y, () -> "Высота: " + PvpClient.maceFall + " бл.",
                () -> PvpClient.maceFall = next(FALLS, PvpClient.maceFall));
        y += 22;
        cycle(l, y, () -> "Жемчуг: " + on(PvpClient.pearlOn), () -> PvpClient.pearlOn = !PvpClient.pearlOn);
        this.addDrawableChild(ButtonWidget.builder(Text.literal(keyLabel()), b -> {
            capturing = true;
            b.setMessage(Text.literal(keyLabel()));
        }).dimensions(r, y, 148, 20).build());
        y += 22;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Сбросить клавишу"), b -> {
            PvpClient.pearlCode = 0;
            PvpClient.save();
            capturing = false;
            this.clearAndInit();
        }).dimensions(l, y, 148, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(r, y, 148, 20).build());
        y += 26;
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(l, y, 300, 20).build());
    }

    private String keyLabel() {
        return capturing ? "Нажми клавишу..." : "Клавиша: " + PvpClient.keyName(PvpClient.pearlCode);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (capturing) {
            int code = input.key();
            capturing = false;
            if (code != GLFW.GLFW_KEY_ESCAPE) {
                PvpClient.pearlCode = code;
                PvpClient.save();
            }
            this.clearAndInit();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, 10, 0xFFC9A8FF);
        ctx.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Копьё: смена слота, рывок, возврат. Булава: падение и прицел на игроке"),
                cx, 176, 0xFF8A7AB0);
        ctx.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("Жемчуг ищется в хотбаре и в инвентаре"), cx, 188, 0xFF8A7AB0);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
