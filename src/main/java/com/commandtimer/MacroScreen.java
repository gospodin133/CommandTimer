package com.commandtimer;

import com.commandtimer.MacroClient.Rec;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class MacroScreen extends Screen {
    private static final int ROWS = 3;

    private int page = 0;
    private String nameDraft = "";
    private TextFieldWidget nameField;
    private final List<ButtonWidget> rowBtns = new ArrayList<>();

    public MacroScreen() {
        super(Text.literal("Макрос"));
    }

    private String mainLabel() {
        if (MacroClient.state == MacroClient.IDLE) {
            return "Начать запись";
        }
        if (MacroClient.state == MacroClient.REC) {
            return "Закончить и сохранить";
        }
        return "Стоп";
    }

    private boolean hasSel() {
        return MacroClient.selected >= 0 && MacroClient.selected < MacroClient.RECS.size();
    }

    private int pages() {
        return Math.max(1, (MacroClient.RECS.size() + ROWS - 1) / ROWS);
    }

    @Override
    protected void init() {
        rowBtns.clear();
        int cx = this.width / 2;

        this.addDrawableChild(ButtonWidget.builder(Text.literal(mainLabel()), b -> {
            if (MacroClient.state == MacroClient.IDLE) {
                MacroClient.beginRecord(this.client);
            } else {
                MacroClient.stopAction(this.client);
                if (this.client.currentScreen == this) {
                    this.clearAndInit();
                }
            }
        }).dimensions(cx - 150, 38, 148, 20).build());

        ButtonWidget play = ButtonWidget.builder(Text.literal("Играть выбранную"), b -> {
            if (hasSel()) {
                MacroClient.beginPlay(this.client, MacroClient.RECS.get(MacroClient.selected));
                if (this.client.currentScreen == this) {
                    this.clearAndInit();
                }
            }
        }).dimensions(cx + 2, 38, 148, 20).build();
        play.active = MacroClient.state == MacroClient.IDLE && hasSel();
        this.addDrawableChild(play);

        page = Math.max(0, Math.min(page, pages() - 1));
        for (int i = 0; i < ROWS; i++) {
            int idx = page * ROWS + i;
            if (idx >= MacroClient.RECS.size()) {
                break;
            }
            final int sel = idx;
            ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> {
                MacroClient.selected = sel;
                nameDraft = MacroClient.RECS.get(sel).name;
                this.clearAndInit();
            }).dimensions(cx - 150, 64 + i * 22, 300, 20).build();
            b.setAlpha(0f);
            rowBtns.add(b);
            this.addDrawableChild(b);
        }

        ButtonWidget prev = ButtonWidget.builder(Text.literal("<"), b -> {
            page--;
            this.clearAndInit();
        }).dimensions(cx - 150, 132, 30, 18).build();
        prev.active = page > 0;
        this.addDrawableChild(prev);

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("Стоп при уроне: " + (MacroClient.stopOnHurt ? "вкл" : "выкл")), b -> {
                    MacroClient.stopOnHurt = !MacroClient.stopOnHurt;
                    MacroClient.save();
                    b.setMessage(Text.literal("Стоп при уроне: " + (MacroClient.stopOnHurt ? "вкл" : "выкл")));
                }).dimensions(cx - 112, 132, 224, 18).build());

        ButtonWidget next = ButtonWidget.builder(Text.literal(">"), b -> {
            page++;
            this.clearAndInit();
        }).dimensions(cx + 120, 132, 30, 18).build();
        next.active = page < pages() - 1;
        this.addDrawableChild(next);

        nameField = new TextFieldWidget(this.textRenderer, cx - 150, 154, 150, 18, Text.literal("Имя"));
        nameField.setMaxLength(24);
        nameField.setPlaceholder(Text.literal("Новое имя записи"));
        nameField.setText(nameDraft);
        nameField.setChangedListener(s -> nameDraft = s);
        this.addDrawableChild(nameField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Имя"), b -> {
            String n = nameDraft == null ? "" : nameDraft.trim();
            if (hasSel() && !n.isEmpty()) {
                MacroClient.RECS.get(MacroClient.selected).name = n;
                MacroClient.save();
                this.clearAndInit();
            }
        }).dimensions(cx + 4, 154, 44, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Удалить"), b -> {
            if (hasSel()) {
                MacroClient.RECS.remove(MacroClient.selected);
                MacroClient.selected = -1;
                nameDraft = "";
                MacroClient.save();
                this.clearAndInit();
            }
        }).dimensions(cx + 52, 154, 98, 18).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(cx - 150, 178, 96, 18).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(cx + 54, 178, 96, 18).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        TextRenderer font = this.textRenderer;
        int cx = this.width / 2;

        ctx.drawCenteredTextWithShadow(font, this.title, cx, 10, 0xFFC9A8FF);
        String st = MacroClient.status;
        if (st.isEmpty()) {
            st = "G: остановить запись или воспроизведение";
        }
        ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(st, 300)), cx, 25, 0xFF8A7AB0);

        for (int i = 0; i < rowBtns.size(); i++) {
            int idx = page * ROWS + i;
            Rec r = MacroClient.RECS.get(idx);
            int y = 64 + i * 22;
            boolean sel = idx == MacroClient.selected;
            if (sel) {
                MusicHud.rounded(ctx, cx - 150, y, 300, 20, 0xFFFF7EC8);
                MusicHud.rounded(ctx, cx - 149, y + 1, 298, 18, 0xFF4A2A8C);
            } else {
                MusicHud.rounded(ctx, cx - 150, y, 300, 20, rowBtns.get(i).isHovered() ? 0xFF3A2570 : 0xFF241546);
            }
            String right = String.format("%.1f", r.n / 20f) + " с";
            ctx.drawTextWithShadow(font, font.trimToWidth(r.name, 200), cx - 144, y + 6, 0xFFFFFFFF);
            ctx.drawTextWithShadow(font, right, cx + 146 - font.getWidth(right), y + 6, 0xFFC9A8FF);
        }
        if (MacroClient.RECS.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Записей пока нет"), cx, 96, 0xFFAAAAAA);
        }
        ctx.drawCenteredTextWithShadow(font, Text.literal((page + 1) + " / " + pages()), cx, 197, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
          }
