package com.commandtimer;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class GuardScreen extends Screen {
    private static final int PER_PAGE = 3;
    private static final int RESULT_ROWS = 2;
    private static final int[] PCTS = {10, 15, 20, 30};
    private static final int[] HUNGER = {8, 6, 4};

    private boolean mobsTab = false;
    private int page = 0;
    private String query = "";
    private String message = "";
    private int messageColor = 0xFF66FF99;
    private List<EntityType<?>> results = new ArrayList<>();
    private final ButtonWidget[] resultButtons = new ButtonWidget[RESULT_ROWS];
    private TextFieldWidget searchField;

    public GuardScreen() {
        super(Text.literal("Страж"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;

        this.addDrawableChild(ButtonWidget.builder(Text.literal(mobsTab ? "Функции" : "[Функции]"), b -> {
            mobsTab = false;
            this.clearAndInit();
        }).dimensions(cx - 150, 24, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(mobsTab ? "[Список мобов]" : "Список мобов"), b -> {
            mobsTab = true;
            page = 0;
            this.clearAndInit();
        }).dimensions(cx - 48, 24, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(cx + 54, 24, 96, 20).build());

        if (mobsTab) {
            initMobs(cx);
        } else {
            initFuncs(cx);
        }
    }

    private static Text toggleText(String name, BooleanSupplier get) {
        return Text.literal(name + ": " + (get.getAsBoolean() ? "вкл" : "выкл"));
    }

    private void addToggle(int x, int y, int w, String name, BooleanSupplier get, Runnable flip) {
        this.addDrawableChild(ButtonWidget.builder(toggleText(name, get), b -> {
            flip.run();
            GuardClient.save();
            b.setMessage(toggleText(name, get));
        }).dimensions(x, y, w, 20).build());
    }

    private static int next(int[] arr, int cur) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i] == cur) {
                return arr[(i + 1) % arr.length];
            }
        }
        return arr[0];
    }

    private void initFuncs(int cx) {
        addToggle(cx - 150, 50, 196, "Панель прочности",
                () -> GuardClient.panel, () -> GuardClient.panel = !GuardClient.panel);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Порог: " + GuardClient.pct + "%"), b -> {
            GuardClient.pct = next(PCTS, GuardClient.pct);
            GuardClient.save();
            b.setMessage(Text.literal("Порог: " + GuardClient.pct + "%"));
        }).dimensions(cx + 50, 50, 100, 20).build());

        addToggle(cx - 150, 74, 300, "Сигнал о низкой прочности",
                () -> GuardClient.warn, () -> GuardClient.warn = !GuardClient.warn);

        addToggle(cx - 150, 98, 300, "Защита от ударов",
                () -> GuardClient.protect, () -> GuardClient.protect = !GuardClient.protect);

        addToggle(cx - 150, 122, 196, "Предупреждение о голоде",
                () -> GuardClient.hunger, () -> GuardClient.hunger = !GuardClient.hunger);

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Порог: " + GuardClient.hungerLevel), b -> {
            GuardClient.hungerLevel = next(HUNGER, GuardClient.hungerLevel);
            GuardClient.save();
            b.setMessage(Text.literal("Порог: " + GuardClient.hungerLevel));
        }).dimensions(cx + 50, 122, 100, 20).build());

        addToggle(cx - 150, 146, 300, "Проверка освещения",
                () -> GuardClient.light, () -> GuardClient.light = !GuardClient.light);
    }

    private void initMobs(int cx) {
        searchField = new TextFieldWidget(this.textRenderer, cx - 150, 48, 300, 20, Text.literal("Поиск"));
        searchField.setMaxLength(40);
        searchField.setPlaceholder(Text.literal("Добавить моба: житель, аксолотль, лошадь..."));
        searchField.setText(query);
        searchField.setChangedListener(s -> {
            query = s;
            refreshResults();
        });
        this.addDrawableChild(searchField);

        for (int i = 0; i < RESULT_ROWS; i++) {
            final int n = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> addMob(n))
                    .dimensions(cx - 150, 72 + i * 19, 300, 18).build();
            resultButtons[i] = b;
            this.addDrawableChild(b);
        }

        int total = GuardClient.MOBS.size();
        int pages = Math.max(1, (total + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= total) {
                break;
            }
            final String id = GuardClient.MOBS.get(idx);
            this.addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> {
                GuardClient.MOBS.remove(id);
                GuardClient.save();
                this.clearAndInit();
            }).dimensions(cx + 126, 122 + i * 20, 24, 18).build());
        }

        ButtonWidget prev = ButtonWidget.builder(Text.literal("<"), b -> {
            page--;
            this.clearAndInit();
        }).dimensions(cx - 150, 184, 40, 20).build();
        prev.active = page > 0;
        this.addDrawableChild(prev);

        ButtonWidget nextBtn = ButtonWidget.builder(Text.literal(">"), b -> {
            page++;
            this.clearAndInit();
        }).dimensions(cx + 110, 184, 40, 20).build();
        nextBtn.active = page < pages - 1;
        this.addDrawableChild(nextBtn);

        refreshResults();
    }

    private void refreshResults() {
        results = GuardClient.searchMobs(query);
        for (int i = 0; i < RESULT_ROWS; i++) {
            ButtonWidget b = resultButtons[i];
            if (b == null) {
                continue;
            }
            if (i < results.size()) {
                b.visible = true;
                b.setMessage(Text.literal(results.get(i).getName().getString()));
            } else {
                b.visible = false;
            }
        }
    }

    private void addMob(int n) {
        if (n >= results.size()) {
            return;
        }
        EntityType<?> t = results.get(n);
        String id = Registries.ENTITY_TYPE.getId(t).toString();
        if (GuardClient.addMob(id)) {
            message = "Добавлен: " + t.getName().getString();
            messageColor = 0xFF66FF99;
        } else {
            message = "Уже в списке: " + t.getName().getString();
            messageColor = 0xFFFF5555;
        }
        query = "";
        this.clearAndInit();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        TextRenderer font = this.textRenderer;

        ctx.drawCenteredTextWithShadow(font, this.title, cx, 10, 0xFFC9A8FF);

        if (!mobsTab) {
            ctx.drawCenteredTextWithShadow(font,
                    Text.literal("Свет: смотри на пол, и сверху покажет, спавнятся ли там мобы"), cx, 172, 0xFFAAAAAA);
            return;
        }

        if (!message.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(message), cx, 112, messageColor);
        } else {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Под защитой:"), cx, 112, 0xFFAAAAAA);
        }

        List<String> mobs = GuardClient.MOBS;
        if (mobs.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Список пуст, никого не защищаем"), cx, 140, 0xFFAAAAAA);
            return;
        }
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= mobs.size()) {
                break;
            }
            int y = 122 + i * 20;
            ctx.fill(cx - 150, y, cx + 120, y + 18, 0x66160B2A);
            ctx.drawTextWithShadow(font, font.trimToWidth(GuardClient.mobName(mobs.get(idx)), 250), cx - 144, y + 5, 0xFFFFFFFF);
        }
        int pages = Math.max(1, (mobs.size() + PER_PAGE - 1) / PER_PAGE);
        ctx.drawCenteredTextWithShadow(font, Text.literal((page + 1) + " / " + pages), cx, 190, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
          }
