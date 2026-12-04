package com.commandtimer;

import com.commandtimer.AutoTradeClient.Deal;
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

public class AutoTradeScreen extends Screen {
    private static final int PER_PAGE = 4;
    private static final int RESULT_ROWS = 3;
    private static final String[] SPEED = {"быстро", "средне", "медленно"};

    private boolean listMode = false;
    private int page = 0;

    private Item give;
    private Item get;
    private boolean pickGive = true;
    private String query = "";
    private String message = "";
    private int messageColor = 0xFF66FF99;
    private List<Item> results = new ArrayList<>();
    private final ButtonWidget[] resultButtons = new ButtonWidget[RESULT_ROWS];
    private TextFieldWidget searchField;

    public AutoTradeScreen() {
        super(Text.literal("Авто-торговля"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;

        this.addDrawableChild(ButtonWidget.builder(Text.literal(listMode ? "Новая сделка" : "[Новая сделка]"), b -> {
            listMode = false;
            this.clearAndInit();
        }).dimensions(cx - 150, 24, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal(listMode ? "[Мои сделки]" : "Мои сделки"), b -> {
            listMode = true;
            page = 0;
            this.clearAndInit();
        }).dimensions(cx - 48, 24, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Меню"),
                        b -> this.client.setScreen(new MainMenuScreen()))
                .dimensions(cx + 54, 24, 96, 20).build());

        if (listMode) {
            initList(cx);
        } else {
            initAdd(cx);
        }
    }

    private String label(Item it) {
        return it == null ? "-" : this.textRenderer.trimToWidth(AutoTradeClient.nameOf(it), 80);
    }

    private void initAdd(int cx) {
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal((pickGive ? "[" : "") + "Отдаю: " + label(give) + (pickGive ? "]" : "")), b -> {
                    pickGive = true;
                    this.clearAndInit();
                }).dimensions(cx - 150, 48, 148, 20).build());

        this.addDrawableChild(ButtonWidget.builder(
                Text.literal((!pickGive ? "[" : "") + "Получаю: " + label(get) + (!pickGive ? "]" : "")), b -> {
                    pickGive = false;
                    this.clearAndInit();
                }).dimensions(cx + 2, 48, 148, 20).build());

        searchField = new TextFieldWidget(this.textRenderer, cx - 150, 72, 300, 20, Text.literal("Поиск"));
        searchField.setMaxLength(40);
        searchField.setPlaceholder(Text.literal(pickGive ? "Что отдаёшь? Например: железо" : "Что получаешь? Например: изумруд"));
        searchField.setText(query);
        searchField.setChangedListener(s -> {
            query = s;
            refreshResults();
        });
        this.addDrawableChild(searchField);

        for (int i = 0; i < RESULT_ROWS; i++) {
            final int n = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> pick(n))
                    .dimensions(cx - 150, 96 + i * 19, 300, 18).build();
            resultButtons[i] = b;
            this.addDrawableChild(b);
        }

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Добавить сделку"), b -> addDeal())
                .dimensions(cx - 150, 156, 300, 20).build());

        refreshResults();
    }

    private void refreshResults() {
        results = AutoTradeClient.search(query);
        for (int i = 0; i < RESULT_ROWS; i++) {
            ButtonWidget b = resultButtons[i];
            if (b == null) {
                continue;
            }
            if (i < results.size()) {
                b.visible = true;
                b.setMessage(Text.literal(AutoTradeClient.nameOf(results.get(i))));
            } else {
                b.visible = false;
            }
        }
    }

    private void pick(int n) {
        if (n >= results.size()) {
            return;
        }
        if (pickGive) {
            give = results.get(n);
            pickGive = false;
        } else {
            get = results.get(n);
        }
        query = "";
        message = "";
        this.clearAndInit();
    }

    private void addDeal() {
        if (give == null || get == null) {
            message = "Выбери и «Отдаю», и «Получаю»";
            messageColor = 0xFFFF5555;
            return;
        }
        if (AutoTradeClient.addDeal(give, get)) {
            message = "Сделка добавлена";
            messageColor = 0xFF66FF99;
            give = null;
            get = null;
            pickGive = true;
            query = "";
            this.clearAndInit();
        } else {
            message = "Такая сделка уже есть";
            messageColor = 0xFFFF5555;
        }
    }

    private Text autoLabel() {
        return Text.literal("Авто: " + (AutoTradeClient.enabled ? "вкл" : "выкл"));
    }

    private Text closeLabel() {
        return Text.literal("Закрывать: " + (AutoTradeClient.closeAfter ? "да" : "нет"));
    }

    private Text speedLabel() {
        return Text.literal("Темп: " + SPEED[Math.max(0, Math.min(2, AutoTradeClient.speed))]);
    }

    private int pages() {
        return Math.max(1, (AutoTradeClient.DEALS.size() + PER_PAGE - 1) / PER_PAGE);
    }

    private void initList(int cx) {
        this.addDrawableChild(ButtonWidget.builder(autoLabel(), b -> {
            AutoTradeClient.enabled = !AutoTradeClient.enabled;
            AutoTradeClient.save();
            b.setMessage(autoLabel());
        }).dimensions(cx - 150, 48, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(closeLabel(), b -> {
            AutoTradeClient.closeAfter = !AutoTradeClient.closeAfter;
            AutoTradeClient.save();
            b.setMessage(closeLabel());
        }).dimensions(cx - 48, 48, 96, 20).build());

        this.addDrawableChild(ButtonWidget.builder(speedLabel(), b -> {
            AutoTradeClient.speed = (AutoTradeClient.speed + 1) % 3;
            AutoTradeClient.save();
            b.setMessage(speedLabel());
        }).dimensions(cx + 54, 48, 96, 20).build());

        page = Math.max(0, Math.min(page, pages() - 1));
        List<Deal> deals = AutoTradeClient.DEALS;
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= deals.size()) {
                break;
            }
            final Deal d = deals.get(idx);
            int y = 74 + i * 20;

            this.addDrawableChild(ButtonWidget.builder(Text.literal(d.on ? "Вкл" : "Выкл"), b -> {
                d.on = !d.on;
                AutoTradeClient.save();
                b.setMessage(Text.literal(d.on ? "Вкл" : "Выкл"));
            }).dimensions(cx + 60, y, 62, 18).build());

            this.addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> {
                AutoTradeClient.DEALS.remove(d);
                AutoTradeClient.save();
                this.clearAndInit();
            }).dimensions(cx + 126, y, 24, 18).build());
        }

        ButtonWidget prev = ButtonWidget.builder(Text.literal("<"), b -> {
            page--;
            this.clearAndInit();
        }).dimensions(cx - 150, 158, 40, 20).build();
        prev.active = page > 0;
        this.addDrawableChild(prev);

        ButtonWidget next = ButtonWidget.builder(Text.literal(">"), b -> {
            page++;
            this.clearAndInit();
        }).dimensions(cx + 110, 158, 40, 20).build();
        next.active = page < pages() - 1;
        this.addDrawableChild(next);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        TextRenderer font = this.textRenderer;

        ctx.drawCenteredTextWithShadow(font, this.title, cx, 10, 0xFFC9A8FF);

        if (listMode) {
            renderList(ctx, cx, font);
        } else {
            renderAdd(ctx, cx, font);
        }

        if (!message.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(message), cx, 184, messageColor);
        }
    }

    private void renderAdd(DrawContext ctx, int cx, TextRenderer font) {
        for (int i = 0; i < Math.min(RESULT_ROWS, results.size()); i++) {
            ctx.drawItem(new ItemStack(results.get(i)), cx - 148, 97 + i * 19);
        }
        if (query.trim().isEmpty()) {
            ctx.drawCenteredTextWithShadow(font,
                    Text.literal(pickGive ? "Впиши, что отдаёшь" : "Впиши, что получаешь"), cx, 120, 0xFFAAAAAA);
        } else if (results.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Ничего не найдено"), cx, 120, 0xFFAAAAAA);
        }
    }

    private void renderList(DrawContext ctx, int cx, TextRenderer font) {
        List<Deal> deals = AutoTradeClient.DEALS;
        if (deals.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Сделок пока нет"), cx, 100, 0xFFAAAAAA);
            ctx.drawCenteredTextWithShadow(font, Text.literal("Добавь первую во вкладке «Новая сделка»"), cx, 112, 0xFFAAAAAA);
            return;
        }
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= deals.size()) {
                break;
            }
            Deal d = deals.get(idx);
            Item a = AutoTradeClient.itemOf(d.give);
            Item b = AutoTradeClient.itemOf(d.get);
            int y = 74 + i * 20;
            ctx.fill(cx - 150, y, cx + 56, y + 18, 0x66160B2A);
            ctx.drawItem(new ItemStack(a), cx - 148, y + 1);
            ctx.drawItem(new ItemStack(b), cx - 130, y + 1);
            String text = AutoTradeClient.nameOf(a) + " > " + AutoTradeClient.nameOf(b);
            ctx.drawTextWithShadow(font, font.trimToWidth(text, 150), cx - 110, y + 5, d.on ? 0xFFFFFFFF : 0xFF777777);
        }
        ctx.drawCenteredTextWithShadow(font, Text.literal((page + 1) + " / " + pages()), cx, 164, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
              }
