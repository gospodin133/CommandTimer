package com.commandtimer;

import net.minecraft.block.Block;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MissionScreen extends Screen {
    private final List<Block> results = new ArrayList<>();
    private final ButtonWidget[] resultButtons = new ButtonWidget[4];
    private TextFieldWidget searchField;
    private TextFieldWidget countField;
    private Block selected;
    private String query = "";
    private String countText = "";
    private String message = "";
    private int messageColor = 0xFFFF5555;

    public MissionScreen() {
        super(Text.literal("Новая миссия"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;

        searchField = new TextFieldWidget(this.textRenderer, cx - 150, 26, 300, 20, Text.literal("Поиск"));
        searchField.setMaxLength(40);
        searchField.setPlaceholder(Text.literal("Поиск блока: алмазная руда, дуб, глина..."));
        searchField.setText(query);
        searchField.setChangedListener(s -> {
            query = s;
            refreshResults();
        });
        this.addDrawableChild(searchField);

        for (int i = 0; i < resultButtons.length; i++) {
            final int idx = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> pick(idx))
                    .dimensions(cx - 150, 50 + i * 19, 300, 18).build();
            resultButtons[i] = b;
            this.addDrawableChild(b);
        }

        countField = new TextFieldWidget(this.textRenderer, cx - 150, 148, 90, 20, Text.literal("Количество"));
        countField.setMaxLength(6);
        countField.setPlaceholder(Text.literal("Кол-во"));
        countField.setText(countText);
        countField.setChangedListener(s -> countText = s);
        this.addDrawableChild(countField);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Создать миссию"), b -> create())
                .dimensions(cx - 54, 148, 204, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Список миссий"),
                        b -> this.client.setScreen(new MissionListScreen()))
                .dimensions(cx - 150, 172, 96, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(cx - 48, 172, 96, 20).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(cx + 54, 172, 96, 20).build());

        refreshResults();
    }

    private void refreshResults() {
        results.clear();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            for (Block b : Registries.BLOCK) {
                if (b.asItem() == Items.AIR) {
                    continue;
                }
                String name = b.getName().getString().toLowerCase(Locale.ROOT);
                String path = Registries.BLOCK.getId(b).getPath();
                if (name.contains(q) || path.contains(q)) {
                    results.add(b);
                }
            }
            results.sort(Comparator.comparingInt(b -> b.getName().getString().length()));
        }
        for (int i = 0; i < resultButtons.length; i++) {
            ButtonWidget btn = resultButtons[i];
            if (btn == null) {
                continue;
            }
            if (i < results.size()) {
                btn.visible = true;
                btn.setMessage(Text.literal(results.get(i).getName().getString()));
            } else {
                btn.visible = false;
            }
        }
    }

    private void pick(int idx) {
        if (idx < results.size()) {
            selected = results.get(idx);
            message = "";
        }
    }

    private void fail(String text) {
        message = text;
        messageColor = 0xFFFF5555;
    }

    private void create() {
        if (selected == null) {
            fail("Сначала выбери блок из списка");
            return;
        }
        int n;
        try {
            n = Integer.parseInt(countField.getText().trim());
        } catch (NumberFormatException e) {
            fail("Количество нужно вписать числом");
            return;
        }
        if (n < 1 || n > 100000) {
            fail("Количество: от 1 до 100000");
            return;
        }
        MissionClient.add(selected, n);
        message = "Миссия создана!";
        messageColor = 0xFF66FF99;
        countField.setText("");
        selected = null;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;

        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, 10, 0xFFC9A8FF);

        for (int i = 0; i < Math.min(resultButtons.length, results.size()); i++) {
            ctx.drawItem(new ItemStack(results.get(i).asItem()), cx - 148, 51 + i * 19);
        }
        if (query.trim().isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Начни вводить название блока"), cx, 80, 0xFFAAAAAA);
        } else if (results.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Ничего не найдено"), cx, 80, 0xFFAAAAAA);
        }

        if (selected != null) {
            ctx.drawItem(new ItemStack(selected.asItem()), cx - 150, 128);
            ctx.drawTextWithShadow(this.textRenderer, "Выбрано: " + selected.getName().getString(), cx - 130, 132, 0xFFFFFFFF);
        } else {
            ctx.drawTextWithShadow(this.textRenderer, "Блок не выбран", cx - 150, 132, 0xFFAAAAAA);
        }

        if (!message.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(message), cx, 198, messageColor);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
    }
