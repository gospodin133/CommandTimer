package com.commandtimer;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.Random;

public class SparkScreen extends Screen {
    private static final String[] CORNERS = {"Право-низ", "Лево-низ", "Право-верх", "Лево-верх"};
    private final float[][] stars = new float[70][3];
    private String draft = SparkClient.d.name;
    private TextFieldWidget nameField;
    private ButtonWidget closeBtn;

    public SparkScreen() {
        super(Text.literal("Питомец"));
        Random r = new Random(5);
        for (float[] s : stars) {
            s[0] = r.nextFloat();
            s[1] = r.nextFloat();
            s[2] = r.nextFloat() * 6.28f;
        }
    }

    private int petX() {
        return this.width / 4 + 10;
    }

    private int petY() {
        return this.height / 2 + 10;
    }

    @Override
    protected void init() {
        int px = this.width / 2 + 6;
        int pw = this.width / 2 - 20;
        int half = pw / 2 - 2;

        ButtonWidget hit = ButtonWidget.builder(Text.literal(""), b -> SparkClient.pet())
                .dimensions(petX() - 50, petY() - 56, 100, 104).build();
        hit.setAlpha(0f);
        this.addDrawableChild(hit);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Погладить"), b -> SparkClient.pet())
                .dimensions(px, 112, half, 18).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Покормить"), b -> SparkClient.feed())
                .dimensions(px + half + 4, 112, half, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Угол: " + CORNERS[SparkClient.d.corner]), b -> {
            SparkClient.d.corner = (SparkClient.d.corner + 1) % 4;
            SparkClient.save();
            b.setMessage(Text.literal("Угол: " + CORNERS[SparkClient.d.corner]));
        }).dimensions(px, 134, half, 18).build());
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("На экране: " + (SparkClient.d.hud ? "да" : "нет")), b -> {
                    SparkClient.d.hud = !SparkClient.d.hud;
                    SparkClient.save();
                    b.setMessage(Text.literal("На экране: " + (SparkClient.d.hud ? "да" : "нет")));
                }).dimensions(px + half + 4, 134, half, 18).build());

        nameField = new TextFieldWidget(this.textRenderer, px, 158, pw - 44, 18, Text.literal("Имя"));
        nameField.setMaxLength(14);
        nameField.setText(draft);
        nameField.setChangedListener(s -> draft = s);
        this.addDrawableChild(nameField);
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Имя"), b -> {
            String n = draft == null ? "" : draft.trim();
            if (!n.isEmpty()) {
                SparkClient.d.name = n;
                SparkClient.save();
                SparkClient.say("Теперь я " + n + "!", 3000);
            }
        }).dimensions(px + pw - 40, 158, 40, 18).build());

        closeBtn = ButtonWidget.builder(Text.literal(""), b -> this.close())
                .dimensions(this.width - 60, 8, 52, 16).build();
        closeBtn.setAlpha(0f);
        this.addDrawableChild(closeBtn);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int h = this.height;
        for (int i = 0; i < h; i += 3) {
            ctx.fill(0, i, this.width, i + 3, MusicHud.lerp(0xFF0B0620, 0xFF241048, i / (float) h));
        }
    }

    private void bar(DrawContext ctx, int x, int y, int w, float ratio, int a, int b, String label) {
        ctx.drawTextWithShadow(this.textRenderer, label, x, y - 10, 0xFFC9A8FF);
        ctx.fill(x, y, x + w, y + 6, 0xFF2A1F45);
        int fw = (int) (w * Math.max(0f, Math.min(1f, ratio)));
        for (int i = 0; i < fw; i++) {
            ctx.fill(x + i, y, x + i + 1, y + 6, MusicHud.lerp(a, b, i / (float) w));
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        long now = System.currentTimeMillis();
        double t = now / 1000.0;
        SparkClient.Data d = SparkClient.d;

        for (float[] s : stars) {
            int a = (int) (80 + 160 * (0.5 + 0.5 * Math.sin(t * 1.5 + s[2])));
            int x = (int) (s[0] * this.width);
            int y = (int) (s[1] * this.height);
            ctx.fill(x, y, x + 1, y + 1, (a << 24) | 0xFFFFFF);
        }

        int px = petX();
        int py = petY();
        for (int k = 0; k < 4; k++) {
            int rx = 60 - k * 10;
            int ry = 11 - k * 2;
            for (int dy = -ry; dy <= ry; dy++) {
                int half = (int) (rx * Math.sqrt(1.0 - (dy * (double) dy) / (ry * (double) ry)));
                ctx.fill(px - half, py + 44 + dy, px + half + 1, py + 45 + dy, (18 << 24) | 0xA77BFF);
            }
        }
        SparkHud.draw(ctx, this.textRenderer, px, py, 4, now);
        SparkHud.bubble(ctx, this.textRenderer, px, py, 4, now, this.width, false);

        int lx = this.width / 2 + 6;
        int pw = this.width / 2 - 20;
        int lv = SparkClient.level();
        ctx.drawTextWithShadow(this.textRenderer, d.name + "  ·  ур. " + lv, lx, 16, 0xFFFFFFFF);
        ctx.drawTextWithShadow(this.textRenderer, "Настроение: " + SparkClient.MOODS[SparkClient.mood(now)],
                lx, 28, 0xFFC9A8FF);

        long lo = SparkClient.xpForLevel(lv);
        long hi = SparkClient.xpForLevel(lv + 1);
        bar(ctx, lx, 58, pw, (d.xp - lo) / (float) Math.max(1, hi - lo), 0xFFA77BFF, 0xFFFF7EC8, "Опыт");
        bar(ctx, lx, 78, pw, d.happy / 100f, 0xFFFF7EC8, 0xFFFFE08A, "Радость");
        bar(ctx, lx, 98, pw, d.energy / 100f, 0xFF6BC5FF, 0xFF9AFFC0, "Сытость");

        boolean hov = closeBtn != null && closeBtn.isHovered();
        MusicHud.rounded(ctx, this.width - 60, 8, 52, 16, hov ? 0xFFC9A8FF : 0x886B54B0);
        MusicHud.rounded(ctx, this.width - 59, 9, 50, 14, hov ? 0xFF3A2570 : 0xFF1C1040);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Закрыть"), this.width - 34, 12, 0xFFFFFFFF);
    }

    @Override
    public void removed() {
        SparkClient.save();
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
          }
