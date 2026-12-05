package com.commandtimer;

import com.commandtimer.MinerClient.Junk;
import com.commandtimer.MinerClient.Rule;
import net.minecraft.block.Block;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class MinerScreen extends Screen {
    private static final int ROWS = 2;
    private static final String[] MODES = {"Любой", "Шёлк", "Удача"};
    private static final int[] KEEPS = {0, 16, 32, 64, 128, 256};

    private int tab = 0;
    private int page = 0;
    private String query = "";
    private String message = "";
    private int messageColor = 0xFF66FF99;
    private List<Block> blockResults = new ArrayList<>();
    private List<Item> itemResults = new ArrayList<>();
    private final ButtonWidget[] resultButtons = new ButtonWidget[ROWS];
    private TextFieldWidget searchField;

    public MinerScreen() {
        super(Text.literal("Шахтёр"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        addTab(cx - 150, "Настройки", 0);
        addTab(cx - 74, "Правила", 1);
        addTab(cx + 2, "Мусор", 2);
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(cx + 78, 24, 72, 20).build());

        if (tab == 0) {
            initSettings(cx);
        } else {
            initList(cx);
        }
    }

    private void addTab(int x, String name, int idx) {
        this.addDrawableChild(ButtonWidget.builder(Text.literal(tab == idx ? "[" + name + "]" : name), b -> {
            tab = idx;
            page = 0;
            query = "";
            message = "";
            this.clearAndInit();
        }).dimensions(x, 24, 72, 20).build());
    }

    private static Text toggleText(String name, BooleanSupplier get) {
        return Text.literal(name + ": " + (get.getAsBoolean() ? "вкл" : "выкл"));
    }

    private void addToggle(int y, String name, BooleanSupplier get, Runnable flip) {
        int cx = this.width / 2;
        this.addDrawableChild(ButtonWidget.builder(toggleText(name, get), b -> {
            flip.run();
            MinerClient.save();
            b.setMessage(toggleText(name, get));
        }).dimensions(cx - 150, y, 300, 20).build());
    }

    private void initSettings(int cx) {
        addToggle(50, "Авто-инструмент", () -> MinerClient.autoTool,
                () -> MinerClient.autoTool = !MinerClient.autoTool);
        addToggle(74, "Вернуть слот после добычи", () -> MinerClient.restoreSlot,
                () -> MinerClient.restoreSlot = !MinerClient.restoreSlot);
        addToggle(98, "Умолчания (руды: удача, стекло: шёлк)", () -> MinerClient.defaults,
                () -> MinerClient.defaults = !MinerClient.defaults);
        addToggle(122, "Авто-мусор", () -> MinerClient.autoTrash,
                () -> MinerClient.autoTrash = !MinerClient.autoTrash);
        addToggle(146, "Мусор только при нехватке места", () -> MinerClient.onlyFull,
                () -> MinerClient.onlyFull = !MinerClient.onlyFull);
    }

    private int total() {
        return tab == 1 ? MinerClient.RULES.size() : MinerClient.JUNK.size();
    }

    private int pages() {
        return Math.max(1, (total() + ROWS - 1) / ROWS);
    }

    private static int nextKeep(int cur) {
        for (int i = 0; i < KEEPS.length; i++) {
            if (KEEPS[i] == cur) {
                return KEEPS[(i + 1) % KEEPS.length];
            }
        }
        return KEEPS[0];
    }

    private void initList(int cx) {
        searchField = new TextFieldWidget(this.textRenderer, cx - 150, 48, 300, 20, Text.literal("Поиск"));
        searchField.setMaxLength(40);
        searchField.setPlaceholder(Text.literal(tab == 1
                ? "Добавить блок: стекло, алмазная руда..."
                : "Добавить мусор: булыжник, гравий..."));
        searchField.setText(query);
        searchField.setChangedListener(s -> {
            query = s;
            refreshResults();
        });
        this.addDrawableChild(searchField);

        for (int i = 0; i < ROWS; i++) {
            final int n = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> pick(n))
                    .dimensions(cx - 150, 72 + i * 19, 300, 18).build();
            resultButtons[i] = b;
            this.addDrawableChild(b);
        }

        page = Math.max(0, Math.min(page, pages() - 1));
        for (int i = 0; i < ROWS; i++) {
            int idx = page * ROWS + i;
            if (idx >= total()) {
                break;
            }
            int y = 126 + i * 20;
            if (tab == 1) {
                final Rule r = MinerClient.RULES.get(idx);
                this.addDrawableChild(ButtonWidget.builder(Text.literal("Режим: " + MODES[r.mode]), b -> {
                    r.mode = (r.mode + 1) % 3;
                    MinerClient.save();
                    b.setMessage(Text.literal("Режим: " + MODES[r.mode]));
                }).dimensions(cx + 24, y, 98, 18).build());
                this.addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> {
                    MinerClient.RULES.remove(r);
                    MinerClient.save();
                    this.clearAndInit();
                }).dimensions(cx + 126, y, 24, 18).build());
            } else {
                final Junk j = MinerClient.JUNK.get(idx);
                this.addDrawableChild(ButtonWidget.builder(Text.literal("Оставлять: " + j.keep), b -> {
                    j.keep = nextKeep(j.keep);
                    MinerClient.save();
                    b.setMessage(Text.literal("Оставлять: " + j.keep));
                }).dimensions(cx + 24, y, 98, 18).build());
                this.addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> {
                    MinerClient.JUNK.remove(j);
                    MinerClient.save();
                    this.clearAndInit();
                }).dimensions(cx + 126, y, 24, 18).build());
            }
        }

        ButtonWidget prev = ButtonWidget.builder(Text.literal("<"), b -> {
            page--;
            this.clearAndInit();
        }).dimensions(cx - 150, 170, 40, 20).build();
        prev.active = page > 0;
        this.addDrawableChild(prev);

        ButtonWidget next = ButtonWidget.builder(Text.literal(">"), b -> {
            page++;
            this.clearAndInit();
        }).dimensions(cx + 110, 170, 40, 20).build();
        next.active = page < pages() - 1;
        this.addDrawableChild(next);

        refreshResults();
    }

    private void refreshResults() {
        if (tab == 1) {
            blockResults = MinerClient.searchBlocks(query);
        } else {
            itemResults = AutoTradeClient.search(query);
        }
        int count = tab == 1 ? blockResults.size() : itemResults.size();
        for (int i = 0; i < ROWS; i++) {
            ButtonWidget b = resultButtons[i];
            if (b == null) {
                continue;
            }
            if (i < count) {
                b.visible = true;
                String name = tab == 1
                        ? blockResults.get(i).getName().getString()
                        : AutoTradeClient.nameOf(itemResults.get(i));
                b.setMessage(Text.literal(name));
            } else {
                b.visible = false;
            }
        }
    }

    private void pick(int n) {
        if (tab == 1) {
            if (n >= blockResults.size()) {
                return;
            }
            Block b = blockResults.get(n);
            if (MinerClient.addRule(b, 1)) {
                message = "Правило добавлено: " + b.getName().getString() + " (режим «Шёлк», меняется кнопкой)";
                messageColor = 0xFF66FF99;
            } else {
                message = "Правило для этого блока уже есть";
                messageColor = 0xFFFF5555;
            }
        } else {
            if (n >= itemResults.size()) {
                return;
            }
            Item it = itemResults.get(n);
            if (MinerClient.addJunk(it)) {
                message = "В мусор добавлено: " + AutoTradeClient.nameOf(it);
                messageColor = 0xFF66FF99;
            } else {
                message = "Этот предмет уже в списке";
                messageColor = 0xFFFF5555;
            }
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

        if (tab == 0) {
            ctx.drawCenteredTextWithShadow(font,
                    Text.literal("Свои правила по блокам: вкладка «Правила»"), cx, 176, 0xFFAAAAAA);
            ctx.drawCenteredTextWithShadow(font,
                    Text.literal("Список мусора: вкладка «Мусор» (зачарованное не трогаю)"), cx, 188, 0xFFAAAAAA);
            return;
        }

        int count = tab == 1 ? blockResults.size() : itemResults.size();
        for (int i = 0; i < Math.min(ROWS, count); i++) {
            ItemStack icon = tab == 1 ? new ItemStack(blockResults.get(i).asItem()) : new ItemStack(itemResults.get(i));
            ctx.drawItem(icon, cx - 148, 73 + i * 19);
        }
        if (query.trim().isEmpty() && message.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(tab == 1
                    ? "Впиши блок, чтобы добавить своё правило"
                    : "Впиши предмет, чтобы добавить в мусор"), cx, 112, 0xFFAAAAAA);
        } else if (!message.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(message, 300)), cx, 112, messageColor);
        } else if (count == 0) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Ничего не найдено"), cx, 112, 0xFFAAAAAA);
        }

        for (int i = 0; i < ROWS; i++) {
            int idx = page * ROWS + i;
            if (idx >= total()) {
                break;
            }
            int y = 126 + i * 20;
            ctx.fill(cx - 150, y, cx + 20, y + 18, 0x66160B2A);
            ItemStack icon;
            String name;
            if (tab == 1) {
                Rule r = MinerClient.RULES.get(idx);
                Block b = MinerClient.blockOf(r.block);
                icon = new ItemStack(b.asItem());
                name = b.getName().getString();
            } else {
                Junk j = MinerClient.JUNK.get(idx);
                Item it = AutoTradeClient.itemOf(j.item);
                icon = new ItemStack(it);
                name = AutoTradeClient.nameOf(it);
            }
            ctx.drawItem(icon, cx - 148, y + 1);
            ctx.drawTextWithShadow(font, font.trimToWidth(name, 126), cx - 128, y + 5, 0xFFFFFFFF);
        }
        if (total() == 0) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Список пуст"), cx, 140, 0xFFAAAAAA);
        }
        ctx.drawCenteredTextWithShadow(font, Text.literal((page + 1) + " / " + pages()), cx, 176, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
                  }
