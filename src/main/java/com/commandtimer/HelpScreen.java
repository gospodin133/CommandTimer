package com.commandtimer;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class HelpScreen extends Screen {
    private static final int ROWS = 7;

    private static final class Row {
        final String keys;
        final String desc;
        final Supplier<Screen> open;

        Row(String keys, String desc, Supplier<Screen> open) {
            this.keys = keys;
            this.desc = desc;
            this.open = open;
        }
    }

    private static final List<Row> ALL = new ArrayList<>();

    static {
        ALL.add(new Row("K   /cmenu", "Главное меню со всеми карточками", MainMenuScreen::new));
        ALL.add(new Row("/ctimer", "Таймер команд: отправка команды по таймеру", TimerScreen::new));
        ALL.add(new Row("/missions", "Миссии на добычу блоков", MissionScreen::new));
        ALL.add(new Row("/find <текст>", "Поиск предмета по запомненным сундукам. Без текста: сброс", null));
        ALL.add(new Row("Меню: Склад", "Что лежит в сундуках, метки над ними", StorageScreen::new));
        ALL.add(new Row("Меню: Авто-торговля", "Сделки для автоматического обмена с жителями", AutoTradeScreen::new));
        ALL.add(new Row("Меню: Страж", "Прочность, защита мобов, голод, проверка света", GuardScreen::new));
        ALL.add(new Row("Меню: Шахтёр", "Авто-инструмент и авто-мусор", MinerScreen::new));
        ALL.add(new Row("/music", "Музыка: библиотека и плейлисты", MusicScreen::new));
        ALL.add(new Row("L   /concert", "Концерт: визуализатор и текст песни", ConcertScreen::new));
        ALL.add(new Row("/fx   зум: C", "Эффекты: аура, лепестки, виньетка, кино-режим", FxScreen::new));
        ALL.add(new Row("/galaxy", "Созвездие", GalaxyScreen::new));
        ALL.add(new Row("/spark", "Питомец", SparkScreen::new));
        ALL.add(new Row("H   /cmds", "Эта справка", null));
    }

    private final List<Row> shown = new ArrayList<>();
    private final ButtonWidget[] hits = new ButtonWidget[ROWS];
    private ButtonWidget prevBtn;
    private ButtonWidget nextBtn;
    private ButtonWidget closeBtn;
    private TextFieldWidget search;
    private String query = "";
    private int page = 0;

    public HelpScreen() {
        super(Text.literal("Команды мода"));
    }

    private int x0() {
        return (this.width - 320) / 2;
    }

    private int y0() {
        return Math.max(4, (this.height - 214) / 2);
    }

    @Override
    protected void init() {
        int x0 = x0();
        int y0 = y0();

        search = new TextFieldWidget(this.textRenderer, x0 + 10, y0 + 28, 300, 18, Text.literal("Поиск"));
        search.setMaxLength(30);
        search.setPlaceholder(Text.literal("Найти команду или функцию..."));
        search.setText(query);
        search.setChangedListener(s -> {
            query = s;
            page = 0;
            refresh();
        });
        this.addDrawableChild(search);

        for (int i = 0; i < ROWS; i++) {
            final int n = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> open(n))
                    .dimensions(x0 + 10, y0 + 52 + i * 21, 300, 19).build();
            b.setAlpha(0f);
            hits[i] = b;
            this.addDrawableChild(b);
        }

        prevBtn = ButtonWidget.builder(Text.literal(""), b -> {
            page--;
            refresh();
        }).dimensions(x0 + 10, y0 + 196, 40, 16).build();
        prevBtn.setAlpha(0f);
        this.addDrawableChild(prevBtn);

        nextBtn = ButtonWidget.builder(Text.literal(""), b -> {
            page++;
            refresh();
        }).dimensions(x0 + 270, y0 + 196, 40, 16).build();
        nextBtn.setAlpha(0f);
        this.addDrawableChild(nextBtn);

        closeBtn = ButtonWidget.builder(Text.literal(""), b -> this.close())
                .dimensions(x0 + 258, y0 + 6, 52, 16).build();
        closeBtn.setAlpha(0f);
        this.addDrawableChild(closeBtn);

        refresh();
    }

    private void refresh() {
        shown.clear();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (Row r : ALL) {
            if (q.isEmpty() || r.keys.toLowerCase(Locale.ROOT).contains(q) || r.desc.toLowerCase(Locale.ROOT).contains(q)) {
                shown.add(r);
            }
        }
        int pages = Math.max(1, (shown.size() + ROWS - 1) / ROWS);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < ROWS; i++) {
            if (hits[i] != null) {
                hits[i].visible = page * ROWS + i < shown.size();
            }
        }
        if (prevBtn != null) {
            prevBtn.active = page > 0;
            nextBtn.active = page < pages - 1;
        }
    }

    private void open(int n) {
        int idx = page * ROWS + n;
        if (idx < shown.size() && shown.get(idx).open != null) {
            this.client.setScreen(shown.get(idx).open.get());
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int x0 = x0();
        int y0 = y0();
        for (int i = 0; i < 214; i += 2) {
            ctx.fill(x0, y0 + i, x0 + 320, y0 + i + 2, MusicHud.lerp(0xF02A1252, 0xF00F0820, i / 214f));
        }
        MusicHud.outline(ctx, x0, y0, x0 + 320, y0 + 214, 0xFFB388FF);
        ctx.fill(x0, y0, x0 + 160, y0 + 2, 0xFFA77BFF);
        ctx.fill(x0 + 160, y0, x0 + 320, y0 + 2, 0xFFFF7EC8);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        TextRenderer font = this.textRenderer;
        int x0 = x0();
        int y0 = y0();

        ctx.drawTextWithShadow(font, "Команды мода", x0 + 10, y0 + 10, 0xFFC9A8FF);

        for (int i = 0; i < ROWS; i++) {
            int idx = page * ROWS + i;
            if (idx >= shown.size()) {
                break;
            }
            Row r = shown.get(idx);
            int y = y0 + 52 + i * 21;
            boolean hov = hits[i].isHovered() && r.open != null;
            MusicHud.rounded(ctx, x0 + 10, y, 300, 19, hov ? 0xFF3A2570 : 0xFF241546);
            ctx.drawTextWithShadow(font, font.trimToWidth(r.keys, 112), x0 + 16, y + 6, 0xFFFF9AD5);
            ctx.drawTextWithShadow(font, font.trimToWidth(r.desc, 176), x0 + 132, y + 6, 0xFFFFFFFF);
        }
        if (shown.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Ничего не найдено"), x0 + 160, y0 + 110, 0xFFAAAAAA);
        }

        int pages = Math.max(1, (shown.size() + ROWS - 1) / ROWS);
        ctx.drawCenteredTextWithShadow(font, Text.literal((page + 1) + " / " + pages), x0 + 160, y0 + 200, 0xFFAAAAAA);
        ctx.drawCenteredTextWithShadow(font, Text.literal("Нажми на строку, чтобы открыть"), x0 + 160, y0 + 18, 0xFF8A7AB0);

        pill(ctx, prevBtn, "<");
        pill(ctx, nextBtn, ">");
        pill(ctx, closeBtn, "Закрыть");
    }

    private void pill(DrawContext ctx, ButtonWidget b, String text) {
        boolean hov = b.isHovered() && b.active;
        int bg = !b.active ? 0xFF1C1236 : (hov ? 0xFF3A2570 : 0xFF2A1A4E);
        MusicHud.rounded(ctx, b.getX(), b.getY(), b.getWidth(), b.getHeight(), hov ? 0xFFC9A8FF : 0x886B54B0);
        MusicHud.rounded(ctx, b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, bg);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(text),
                b.getX() + b.getWidth() / 2, b.getY() + 4, b.active ? 0xFFFFFFFF : 0xFF6A5B90);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
    }
