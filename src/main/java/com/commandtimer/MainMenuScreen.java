package com.commandtimer;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class MainMenuScreen extends Screen {
    private static final int CW = 104;
    private static final int CH = 92;
    private static final int GAP = 10;
    private static final int PER_ROW = 3;

    private static final int PURPLE = 0xFFA77BFF;
    private static final int PINK = 0xFFFF7EC8;

    private static final Item[] MISSION_ICONS = {
            Items.DIAMOND_PICKAXE, Items.DIAMOND, Items.EMERALD, Items.NETHER_STAR
    };

    private static class Entry {
        final String title;
        final Supplier<String> line1;
        final Supplier<String> line2;
        final Supplier<ItemStack> icon;
        final Supplier<Screen> target;
        float lift;
        ButtonWidget button;

        Entry(String title, Supplier<String> line1, Supplier<String> line2,
              Supplier<ItemStack> icon, Supplier<Screen> target) {
            this.title = title;
            this.line1 = line1;
            this.line2 = line2;
            this.icon = icon;
            this.target = target;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public MainMenuScreen() {
        super(Text.literal("Меню"));

        entries.add(new Entry("Таймер команд",
                () -> "Активных: " + CommandTimerClient.TASKS.size(),
                () -> "",
                () -> new ItemStack(Items.CLOCK),
                TimerScreen::new));

        entries.add(new Entry("Миссии",
                () -> "Активных: " + MissionClient.ACTIVE.size(),
                () -> "Выполнено: " + MissionClient.DONE.size(),
                MainMenuScreen::missionIcon,
                MissionScreen::new));

        entries.add(new Entry("Склад",
                () -> "Запомнено: " + StorageClient.BOXES.size(),
                () -> StorageClient.query.isEmpty() ? "" : "Поиск: " + StorageClient.query,
                () -> new ItemStack(Items.CHEST),
                StorageScreen::new));
        
        entries.add(new Entry("Авто-торговля",
                () -> "Сделок: " + AutoTradeClient.DEALS.size(),
                () -> AutoTradeClient.enabled ? "Включена" : "Выключена",
                () -> new ItemStack(Items.EMERALD),
                AutoTradeScreen::new));
 
        entries.add(new Entry("Страж",
                () -> "Защита: " + GuardClient.MOBS.size() + " мобов",
                () -> GuardClient.protect ? "Защита включена" : "Защита выключена",
                () -> new ItemStack(Items.SHIELD),
                GuardScreen::new));
        
        entries.add(new Entry("Шахтёр",
                () -> "Инструмент: " + (MinerClient.autoTool ? "вкл" : "выкл"),
                () -> "Мусор: " + (MinerClient.autoTrash ? "вкл" : "выкл"),
                () -> new ItemStack(Items.NETHERITE_PICKAXE),
                MinerScreen::new));
        
        entries.add(new Entry("Музыка",
                () -> "Треков: " + MusicClient.TRACKS.size(),
                () -> MusicClient.playing && MusicClient.current != null ? "Играет: " + MusicClient.current.title : "Остановлено",
                () -> new ItemStack(Items.JUKEBOX),
                MusicScreen::new));
        
        entries.add(new Entry("Эффекты",
                () -> "Аура: " + (FxClient.cfg.auraOn ? FxClient.AURA_NAMES[FxClient.cfg.auraType] : "выкл"),
                () -> "Зум: клавиша C",
                () -> new ItemStack(Items.CHERRY_LEAVES),
                FxScreen::new));
        
        entries.add(new Entry("Макрос",
                () -> "Записей: " + MacroClient.RECS.size(),
                () -> MacroClient.state == MacroClient.REC ? "Идёт запись"
                        : (MacroClient.state == MacroClient.PLAY ? "Воспроизведение" : "Клавиша G: стоп"),
                () -> new ItemStack(Items.COMMAND_BLOCK),
                MacroScreen::new));
        
        entries.add(new Entry("ПвП",
                () -> "Копьё: " + (PvpClient.spearOn ? "вкл" : "выкл"),
                () -> "Булава: " + (PvpClient.maceOn ? "вкл" : "выкл"),
                () -> new ItemStack(Items.ENDER_PEARL),
                PvpScreen::new));
        
        // Новые карточки добавляются сюда, по одной строке на карточку
    }

    private static ItemStack missionIcon() {
        int i = (int) ((System.currentTimeMillis() / 1200) % MISSION_ICONS.length);
        return new ItemStack(MISSION_ICONS[i]);
    }

    @Override
    protected void init() {
        int n = entries.size();
        int perRow = Math.max(1, Math.min(PER_ROW, (this.width - 10 + GAP) / (CW + GAP)));
        int rows = (n + perRow - 1) / perRow;
        int totalH = rows * CH + (rows - 1) * GAP;
        int top = Math.max(34, (this.height - totalH) / 2 - 6);

        for (int i = 0; i < n; i++) {
            Entry e = entries.get(i);
            int row = i / perRow;
            int col = i % perRow;
            int inRow = Math.min(perRow, n - row * perRow);
            int rowW = inRow * CW + (inRow - 1) * GAP;
            int x = (this.width - rowW) / 2 + col * (CW + GAP);
            int y = top + row * (CH + GAP);

            ButtonWidget b = ButtonWidget.builder(Text.literal(e.title),
                    btn -> this.client.setScreen(e.target.get())).dimensions(x, y, CW, CH).build();
            b.setAlpha(0f);
            e.button = b;
            this.addDrawableChild(b);
        }

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> this.close())
                .dimensions(this.width / 2 - 50, Math.min(this.height - 28, top + totalH + 14), 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 12, 0xFFC9A8FF);
        for (Entry e : entries) {
            drawCard(ctx, e);
        }
    }

    private void drawCard(DrawContext ctx, Entry e) {
        ButtonWidget b = e.button;
        if (b == null) {
            return;
        }
        TextRenderer font = this.textRenderer;
        boolean hover = b.isHovered();
        e.lift += ((hover ? 4f : 0f) - e.lift) * 0.25f;

        int x = b.getX();
        int y = b.getY() - Math.round(e.lift);
        int accent = hover ? PINK : PURPLE;

        ctx.fill(x, y, x + CW, y + CH, hover ? 0xE02A1650 : 0xC0160B2A);
        outline(ctx, x, y, x + CW, y + CH, hover ? 0xFFC9A8FF : 0x99B388FF);
        ctx.fill(x, y, x + CW / 2, y + 3, PURPLE);
        ctx.fill(x + CW / 2, y, x + CW, y + 3, PINK);

        int bx = x + CW / 2 - 18;
        int by = y + 14;
        ctx.fill(bx, by, bx + 36, by + 36, 0xFF2A1F45);
        outline(ctx, bx, by, bx + 36, by + 36, accent);
        ctx.drawItem(e.icon.get(), bx + 10, by + 10);

        int cx = x + CW / 2;
        ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(e.title, CW - 8)), cx, y + 58, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(e.line1.get(), CW - 8)), cx, y + 71, 0xFFC9A8FF);
        String l2 = e.line2.get();
        if (!l2.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(l2, CW - 8)), cx, y + 81, 0xFFAAAAAA);
        }
    }

    private static void outline(DrawContext c, int x1, int y1, int x2, int y2, int col) {
        c.fill(x1, y1, x2, y1 + 1, col);
        c.fill(x1, y2 - 1, x2, y2, col);
        c.fill(x1, y1, x1 + 1, y2, col);
        c.fill(x2 - 1, y1, x2, y2, col);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
                       }
