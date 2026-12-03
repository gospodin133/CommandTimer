package com.commandtimer;

import com.commandtimer.StorageClient.Hit;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class StorageScreen extends Screen {
    private static final int ROWS = 4;

    private TextFieldWidget searchField;
    private String draft = StorageClient.query;
    private List<Hit> preview = new ArrayList<>();

    public StorageScreen() {
        super(Text.literal("Склад"));
    }

    private Text fitLabel() {
        return Text.literal("Подходит сюда: " + (StorageClient.fitHint ? "вкл" : "выкл"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;

        searchField = new TextFieldWidget(this.textRenderer, cx - 150, 26, 300, 20, Text.literal("Поиск"));
        searchField.setMaxLength(40);
        searchField.setPlaceholder(Text.literal("Что ищем? Например: железо, алмаз, бревно"));
        searchField.setText(draft);
        searchField.setChangedListener(s -> {
            draft = s;
            refreshPreview();
        });
        this.addDrawableChild(searchField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Искать"), b -> {
            StorageClient.setQuery(draft);
            refreshPreview();
        }).dimensions(cx - 150, 50, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Сбросить поиск"), b -> {
            StorageClient.clearQuery();
            searchField.setText("");
            refreshPreview();
        }).dimensions(cx - 48, 50, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(cx + 54, 50, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(fitLabel(), b -> {
            StorageClient.toggleFit();
            b.setMessage(fitLabel());
        }).dimensions(cx - 150, 174, 196, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(cx + 52, 174, 98, 20).build());

        refreshPreview();
    }

    private void refreshPreview() {
        preview = StorageClient.search(this.client, draft);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        TextRenderer font = this.textRenderer;

        ctx.drawCenteredTextWithShadow(font, this.title, cx, 10, 0xFFC9A8FF);

        if (draft.trim().isEmpty()) {
            String hint = StorageClient.query.isEmpty()
                    ? "Впиши название предмета и нажми «Искать»"
                    : "Активный поиск: " + StorageClient.query;
            ctx.drawCenteredTextWithShadow(font, Text.literal(hint), cx, 100, 0xFFAAAAAA);
        } else if (preview.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Ничего не найдено в запомненных сундуках"), cx, 100, 0xFFAAAAAA);
        }

        for (int i = 0; i < Math.min(ROWS, preview.size()); i++) {
            Hit h = preview.get(i);
            int y = 76 + i * 20;
            ctx.fill(cx - 150, y, cx + 150, y + 18, 0x66160B2A);
            ctx.drawItem(new ItemStack(StorageClient.itemOf(h.icon)), cx - 148, y + 1);

            String where = h.dist == Double.MAX_VALUE
                    ? "[" + StorageClient.dimName(h.box.dim) + "]"
                    : (int) h.dist + " м";
            String right = "×" + h.total + " · " + StorageClient.ageText(h.box.seen);
            int rw = font.getWidth(right);
            String left = StorageClient.blockName(h.box) + "  " + h.box.x + " " + h.box.y + " " + h.box.z + "  " + where;
            ctx.drawTextWithShadow(font, font.trimToWidth(left, 300 - 24 - rw - 12), cx - 128, y + 5, 0xFFFFFFFF);
            ctx.drawTextWithShadow(font, right, cx + 146 - rw, y + 5, 0xFFC9A8FF);
        }

        String footer = "Запомнено контейнеров: " + StorageClient.BOXES.size();
        if (preview.size() > ROWS) {
            footer += " · ещё результатов: " + (preview.size() - ROWS);
        }
        ctx.drawCenteredTextWithShadow(font, Text.literal(footer), cx, 162, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
                     }
