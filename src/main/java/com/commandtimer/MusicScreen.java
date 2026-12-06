package com.commandtimer;

import com.commandtimer.MusicClient.Playlist;
import com.commandtimer.MusicClient.Track;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class MusicScreen extends Screen {
    private static final int W = 330;
    private static final int H = 224;
    private static final int ROWS = 5;
    private static final int PROWS = 4;

    private static final String[] PLAY = {"X....", "XX...", "XXX..", "XXXX.", "XXXXX", "XXXX.", "XXX..", "XX...", "X...."};
    private static final String[] STOP = {"XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX", "XXXXXXX"};
    private static final String[] NEXT = {
            "X.....XX", "XX....XX", "XXX...XX", "XXXX..XX", "XXXXX.XX", "XXXX..XX", "XXX...XX", "XX....XX", "X.....XX"};
    private static final String[] PREV = {
            "XX.....X", "XX....XX", "XX...XXX", "XX..XXXX", "XX.XXXXX", "XX..XXXX", "XX...XXX", "XX....XX", "XX.....X"};

    private static int tab = 0;
    private int libPage = 0;
    private int trPage = 0;
    private String nameText = "";
    private TextFieldWidget nameField;

    private static class Pill {
        final ButtonWidget b;
        final String text;
        final boolean on;

        Pill(ButtonWidget b, String text, boolean on) {
            this.b = b;
            this.text = text;
            this.on = on;
        }
    }

    private static class RowHit {
        final ButtonWidget b;
        final String title;
        final String right;
        final Track track;
        final boolean selected;

        RowHit(ButtonWidget b, String title, String right, Track track, boolean selected) {
            this.b = b;
            this.title = title;
            this.right = right;
            this.track = track;
            this.selected = selected;
        }
    }

    private final List<Pill> pills = new ArrayList<>();
    private final List<RowHit> rows = new ArrayList<>();
    private ButtonWidget playBtn;
    private ButtonWidget prevBtn;
    private ButtonWidget nextBtn;

    public MusicScreen() {
        super(Text.literal("Музыка"));
    }

    private int x0() {
        return (this.width - W) / 2;
    }

    private int y0() {
        return Math.max(2, (this.height - H) / 2);
    }

    private ButtonWidget hit(int x, int y, int w, int h, Runnable action) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(""), btn -> action.run())
                .dimensions(x, y, w, h).build();
        b.setAlpha(0f);
        this.addDrawableChild(b);
        return b;
    }

    private void pill(int x, int y, int w, String text, boolean on, Runnable action) {
        pills.add(new Pill(hit(x, y, w, 18, action), text, on));
    }

    private void row(int x, int y, int w, String title, String right, Track t, boolean sel, Runnable action) {
        rows.add(new RowHit(hit(x, y, w, 20, action), title, right, t, sel));
    }

    private void switchTab(int t) {
        tab = t;
        libPage = 0;
        trPage = 0;
        this.clearAndInit();
    }

    @Override
    protected void init() {
        pills.clear();
        rows.clear();
        int x0 = x0();
        int y0 = y0();

        pill(x0 + 10, y0 + 8, 70, "Плеер", tab == 0, () -> switchTab(0));
        pill(x0 + 84, y0 + 8, 88, "Библиотека", tab == 1, () -> switchTab(1));
        pill(x0 + 176, y0 + 8, 88, "Плейлисты", tab == 2, () -> switchTab(2));
        pill(x0 + 268, y0 + 8, 52, "Меню", false, () -> this.client.setScreen(new MainMenuScreen()));

        if (tab == 0) {
            initPlayer(x0, y0);
        } else if (tab == 1) {
            initLibrary(x0, y0);
        } else {
            initPlaylists(x0, y0);
        }
    }

    // ---------- плеер ----------

    private void initPlayer(int x0, int y0) {
        int rx = x0 + 130;
        int px = rx + 41;
        prevBtn = hit(px, y0 + 108, 28, 28, () -> MusicClient.prev(this.client));
        playBtn = hit(px + 36, y0 + 104, 36, 36, () -> MusicClient.toggle(this.client));
        nextBtn = hit(px + 80, y0 + 108, 28, 28, () -> MusicClient.next(this.client));

        pill(rx, y0 + 146, 92, "Случайно: " + (MusicClient.shuffle ? "да" : "нет"), MusicClient.shuffle, () -> {
            MusicClient.toggleShuffle();
            this.clearAndInit();
        });
        pill(rx + 98, y0 + 146, 92, "Повтор: " + MusicClient.REPEAT[MusicClient.repeat], MusicClient.repeat != 0, () -> {
            MusicClient.cycleRepeat();
            this.clearAndInit();
        });
        pill(rx, y0 + 170, 190, "Мини-плеер на экране: " + (MusicClient.mini ? "вкл" : "выкл"), MusicClient.mini, () -> {
            MusicClient.toggleMini();
            this.clearAndInit();
        });
    }

    private void drawPlayer(DrawContext ctx, int x0, int y0) {
        TextRenderer font = this.textRenderer;
        Track t = MusicClient.current;

        MusicHud.cover(ctx, t, x0 + 14, y0 + 36, 104);
        MusicHud.outline(ctx, x0 + 13, y0 + 35, x0 + 119, y0 + 141, 0xFFB388FF);
        MusicHud.bars(ctx, x0 + 14, y0 + 146, 104, 22, MusicClient.playing);

        int rx = x0 + 130;
        String title = t == null ? "Ничего не играет" : t.title;
        ctx.drawTextWithShadow(font, font.trimToWidth(title, 190), rx, y0 + 40, 0xFFFFFFFF);
        String sub = t == null
                ? "Открой «Библиотеку» и выбери трек"
                : MusicClient.queueName + " · " + (MusicClient.queuePos() + 1) + " / " + MusicClient.queueSize();
        ctx.drawTextWithShadow(font, font.trimToWidth(sub, 190), rx, y0 + 54, 0xFFC9A8FF);

        long el = MusicClient.elapsed * 50;
        String left = MusicClient.formatMs(t == null ? 0 : el);
        String right = t != null && t.ms > 0 ? MusicClient.formatMs(t.ms) : "--:--";
        ctx.drawTextWithShadow(font, left, rx, y0 + 74, 0xFFFFFFFF);
        ctx.drawTextWithShadow(font, right, rx + 190 - font.getWidth(right), y0 + 74, 0xFFAAAAAA);

        int by = y0 + 88;
        MusicHud.rounded(ctx, rx, by, 190, 6, 0xFF2A1F45);
        float ratio = t != null && t.ms > 0 ? Math.min(1f, el / (float) t.ms) : 0f;
        int fw = (int) (190 * ratio);
        for (int i = 0; i < fw; i++) {
            ctx.fill(rx + i, by, rx + i + 1, by + 6, MusicHud.lerp(0xFFA77BFF, 0xFFFF7EC8, i / 190f));
        }
        if (fw > 0) {
            ctx.fill(rx + fw - 1, by - 2, rx + fw + 2, by + 8, 0xFFFFFFFF);
        }

        controlBox(ctx, prevBtn, PREV, false);
        controlBox(ctx, nextBtn, NEXT, false);
        controlBox(ctx, playBtn, MusicClient.playing ? STOP : PLAY, true);

        String st = MusicClient.status;
        if (!st.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(st, W - 20)), x0 + W / 2, y0 + 194, 0xFFFFC857);
        }
        ctx.drawCenteredTextWithShadow(font, Text.literal("Громкость: ползунок «Музыка» в настройках игры"),
                x0 + W / 2, y0 + 208, 0xFF8A7AB0);
    }

    private void controlBox(DrawContext ctx, ButtonWidget b, String[] icon, boolean big) {
        if (b == null) {
            return;
        }
        boolean hov = b.isHovered();
        int col = big ? (hov ? 0xFFFF9AD5 : 0xFFFF7EC8) : (hov ? 0xFF5A38A8 : 0xFF3A2570);
        MusicHud.rounded(ctx, b.getX(), b.getY(), b.getWidth(), b.getHeight(), col);
        drawIcon(ctx, icon, b.getX() + b.getWidth() / 2, b.getY() + b.getHeight() / 2, 2,
                big ? 0xFF1A0B2E : 0xFFFFFFFF);
    }

    private static void drawIcon(DrawContext ctx, String[] r, int cx, int cy, int s, int color) {
        int ox = cx - r[0].length() * s / 2;
        int oy = cy - r.length * s / 2;
        for (int i = 0; i < r.length; i++) {
            for (int k = 0; k < r[i].length(); k++) {
                if (r[i].charAt(k) == 'X') {
                    ctx.fill(ox + k * s, oy + i * s, ox + (k + 1) * s, oy + (i + 1) * s, color);
                }
            }
        }
    }

    // ---------- библиотека ----------

    private void initLibrary(int x0, int y0) {
        pill(x0 + 166, y0 + 34, 150, "Обновить библиотеку", false, () -> MusicClient.rebuild(this.client));

        int total = MusicClient.TRACKS.size();
        int pages = Math.max(1, (total + ROWS - 1) / ROWS);
        libPage = Math.max(0, Math.min(libPage, pages - 1));

        for (int i = 0; i < ROWS; i++) {
            int idx = libPage * ROWS + i;
            if (idx >= total) {
                break;
            }
            final Track t = MusicClient.TRACKS.get(idx);
            int y = y0 + 70 + i * 22;
            boolean sel = MusicClient.current != null && MusicClient.current.id.equals(t.id) && MusicClient.playing;
            row(x0 + 14, y, 274, t.title, t.ms > 0 ? MusicClient.formatMs(t.ms) : "--:--", t, sel,
                    () -> MusicClient.play(t, MusicClient.allIds(), "Библиотека"));
            pill(x0 + 292, y + 1, 24, "+", false, () -> {
                if (MusicClient.PLAYLISTS.isEmpty()) {
                    MusicClient.status = "Сначала создай плейлист во вкладке «Плейлисты»";
                } else if (MusicClient.addToPlaylist(MusicClient.selPl, t.id)) {
                    MusicClient.status = "Добавлено в «" + MusicClient.selName() + "»";
                } else {
                    MusicClient.status = "Этот трек уже в «" + MusicClient.selName() + "»";
                }
            });
        }

        ButtonWidget prev = hit(x0 + 14, y0 + 190, 30, 18, () -> {
            libPage--;
            this.clearAndInit();
        });
        prev.active = libPage > 0;
        pills.add(new Pill(prev, "<", false));

        ButtonWidget next = hit(x0 + 286, y0 + 190, 30, 18, () -> {
            libPage++;
            this.clearAndInit();
        });
        next.active = libPage < pages - 1;
        pills.add(new Pill(next, ">", false));

        pill(x0 + 90, y0 + 190, 150, "В плейлист: " + MusicClient.selName(), false, () -> {
            MusicClient.cycleSel();
            this.clearAndInit();
        });
    }

    private void drawLibrary(DrawContext ctx, int x0, int y0) {
        TextRenderer font = this.textRenderer;
        ctx.drawTextWithShadow(font, "Треков: " + MusicClient.TRACKS.size(), x0 + 14, y0 + 39, 0xFFFFFFFF);

        String p = MusicClient.musicDir().toString();
        if (p.length() > 54) {
            p = "..." + p.substring(p.length() - 51);
        }
        ctx.drawTextWithShadow(font, "Папка: " + p, x0 + 14, y0 + 56, 0xFF8A7AB0);

        if (MusicClient.TRACKS.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal("Библиотека пуста"), x0 + W / 2, y0 + 100, 0xFFAAAAAA);
            ctx.drawCenteredTextWithShadow(font, Text.literal("Положи .ogg в папку выше и нажми «Обновить»"),
                    x0 + W / 2, y0 + 114, 0xFFAAAAAA);
        }
        int pages = Math.max(1, (MusicClient.TRACKS.size() + ROWS - 1) / ROWS);
        ctx.drawCenteredTextWithShadow(font, Text.literal((libPage + 1) + "/" + pages), x0 + 265, y0 + 195, 0xFFAAAAAA);

        String st = MusicClient.status;
        if (!st.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(st, W - 20)), x0 + W / 2, y0 + 212, 0xFFFFC857);
        }
    }

    // ---------- плейлисты ----------

    private void initPlaylists(int x0, int y0) {
        nameField = new TextFieldWidget(this.textRenderer, x0 + 14, y0 + 34, 150, 18, Text.literal("Название"));
        nameField.setMaxLength(20);
        nameField.setPlaceholder(Text.literal("Название плейлиста"));
        nameField.setText(nameText);
        nameField.setChangedListener(s -> nameText = s);
        this.addDrawableChild(nameField);

        pill(x0 + 170, y0 + 34, 70, "Создать", false, () -> {
            MusicClient.createPlaylist(nameText);
            nameText = "";
            trPage = 0;
            this.clearAndInit();
        });
        pill(x0 + 246, y0 + 34, 70, "Удалить", false, () -> {
            MusicClient.deletePlaylist(MusicClient.selPl);
            trPage = 0;
            this.clearAndInit();
        });

        int total = MusicClient.PLAYLISTS.size();
        int plPage = MusicClient.selPl < 0 ? 0 : MusicClient.selPl / PROWS;
        for (int i = 0; i < PROWS; i++) {
            int idx = plPage * PROWS + i;
            if (idx >= total) {
                break;
            }
            final int sel = idx;
            Playlist pl = MusicClient.PLAYLISTS.get(idx);
            row(x0 + 14, y0 + 66 + i * 22, 120, pl.name, String.valueOf(pl.ids.size()), null,
                    idx == MusicClient.selPl, () -> {
                        MusicClient.selPl = sel;
                        trPage = 0;
                        this.clearAndInit();
                    });
        }

        final Playlist cur = MusicClient.selPl >= 0 && MusicClient.selPl < total
                ? MusicClient.PLAYLISTS.get(MusicClient.selPl) : null;
        List<Track> tracks = new ArrayList<>();
        if (cur != null) {
            for (String id : cur.ids) {
                Track t = MusicClient.byId(id);
                if (t != null) {
                    tracks.add(t);
                }
            }
        }
        int pages = Math.max(1, (tracks.size() + PROWS - 1) / PROWS);
        trPage = Math.max(0, Math.min(trPage, pages - 1));
        final List<Track> tracksFinal = tracks;
        for (int i = 0; i < PROWS; i++) {
            int idx = trPage * PROWS + i;
            if (idx >= tracks.size()) {
                break;
            }
            final Track t = tracks.get(idx);
            int y = y0 + 66 + i * 22;
            boolean playingNow = MusicClient.current != null && MusicClient.current.id.equals(t.id) && MusicClient.playing;
            row(x0 + 142, y, 148, t.title, "", t, playingNow, () -> {
                List<String> ids = new ArrayList<>();
                for (Track x : tracksFinal) {
                    ids.add(x.id);
                }
                MusicClient.play(t, ids, cur.name);
            });
            pill(x0 + 294, y + 1, 22, "-", false, () -> {
                MusicClient.removeFromPlaylist(MusicClient.selPl, t.id);
                this.clearAndInit();
            });
        }

        pill(x0 + 14, y0 + 158, 120, "Играть плейлист", false, () -> {
            if (!tracksFinal.isEmpty() && cur != null) {
                List<String> ids = new ArrayList<>();
                for (Track x : tracksFinal) {
                    ids.add(x.id);
                }
                MusicClient.play(tracksFinal.get(0), ids, cur.name);
            }
        });

        ButtonWidget prev = hit(x0 + 142, y0 + 158, 30, 18, () -> {
            trPage--;
            this.clearAndInit();
        });
        prev.active = trPage > 0;
        pills.add(new Pill(prev, "<", false));

        ButtonWidget next = hit(x0 + 286, y0 + 158, 30, 18, () -> {
            trPage++;
            this.clearAndInit();
        });
        next.active = trPage < pages - 1;
        pills.add(new Pill(next, ">", false));
    }

    private void drawPlaylists(DrawContext ctx, int x0, int y0) {
        TextRenderer font = this.textRenderer;
        ctx.drawTextWithShadow(font, "Плейлисты", x0 + 14, y0 + 55, 0xFFC9A8FF);
        ctx.drawTextWithShadow(font, "Треки: " + MusicClient.selName(), x0 + 142, y0 + 55, 0xFFC9A8FF);

        if (MusicClient.PLAYLISTS.isEmpty()) {
            ctx.drawTextWithShadow(font, "Пока пусто", x0 + 22, y0 + 74, 0xFFAAAAAA);
        }
        ctx.drawCenteredTextWithShadow(font, Text.literal((trPage + 1) + ""), x0 + 229, y0 + 163, 0xFFAAAAAA);
        ctx.drawCenteredTextWithShadow(font, Text.literal("Добавляй треки кнопкой + во вкладке «Библиотека»"),
                x0 + W / 2, y0 + 190, 0xFF8A7AB0);

        String st = MusicClient.status;
        if (!st.isEmpty()) {
            ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(st, W - 20)), x0 + W / 2, y0 + 208, 0xFFFFC857);
        }
    }

    // ---------- рисование ----------

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int x0 = x0();
        int y0 = y0();
        for (int i = 0; i < H; i += 2) {
            ctx.fill(x0, y0 + i, x0 + W, y0 + i + 2, MusicHud.lerp(0xF02A1252, 0xF00F0820, i / (float) H));
        }
        MusicHud.outline(ctx, x0, y0, x0 + W, y0 + H, 0xFFB388FF);
        MusicHud.outline(ctx, x0 + 1, y0 + 1, x0 + W - 1, y0 + H - 1, 0x886B54B0);
        ctx.fill(x0, y0, x0 + W / 2, y0 + 2, 0xFFA77BFF);
        ctx.fill(x0 + W / 2, y0, x0 + W, y0 + 2, 0xFFFF7EC8);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int x0 = x0();
        int y0 = y0();

        if (tab == 0) {
            drawPlayer(ctx, x0, y0);
        } else if (tab == 1) {
            drawLibrary(ctx, x0, y0);
        } else {
            drawPlaylists(ctx, x0, y0);
        }

        for (RowHit r : rows) {
            drawRow(ctx, r);
        }
        for (Pill p : pills) {
            drawPill(ctx, p);
        }
    }

    private void drawPill(DrawContext ctx, Pill p) {
        ButtonWidget b = p.b;
        boolean hov = b.isHovered() && b.active;
        int bg = !b.active ? 0xFF1C1236 : (p.on ? 0xFF6B3FD0 : (hov ? 0xFF3A2570 : 0xFF2A1A4E));
        int border = !b.active ? 0x663A2B6B : (p.on || hov ? 0xFFC9A8FF : 0x886B54B0);
        MusicHud.rounded(ctx, b.getX(), b.getY(), b.getWidth(), b.getHeight(), border);
        MusicHud.rounded(ctx, b.getX() + 1, b.getY() + 1, b.getWidth() - 2, b.getHeight() - 2, bg);
        TextRenderer font = this.textRenderer;
        ctx.drawCenteredTextWithShadow(font, Text.literal(font.trimToWidth(p.text, b.getWidth() - 6)),
                b.getX() + b.getWidth() / 2, b.getY() + 5, b.active ? 0xFFFFFFFF : 0xFF6A5B90);
    }

    private void drawRow(DrawContext ctx, RowHit r) {
        ButtonWidget b = r.b;
        boolean hov = b.isHovered();
        int x = b.getX();
        int y = b.getY();
        int w = b.getWidth();
        int h = b.getHeight();
        if (r.selected) {
            MusicHud.rounded(ctx, x, y, w, h, 0xFFFF7EC8);
            MusicHud.rounded(ctx, x + 1, y + 1, w - 2, h - 2, 0xFF4A2A8C);
        } else {
            MusicHud.rounded(ctx, x, y, w, h, hov ? 0xFF3A2570 : 0xFF241546);
        }
        TextRenderer font = this.textRenderer;
        int tx = x + 6;
        if (r.track != null) {
            MusicHud.cover(ctx, r.track, x + 3, y + 1, 18);
            tx = x + 26;
        }
        int rightW = r.right.isEmpty() ? 0 : font.getWidth(r.right) + 8;
        ctx.drawTextWithShadow(font, font.trimToWidth(r.title, w - (tx - x) - rightW - 4), tx, y + 6, 0xFFFFFFFF);
        if (!r.right.isEmpty()) {
            ctx.drawTextWithShadow(font, r.right, x + w - font.getWidth(r.right) - 6, y + 6, 0xFFC9A8FF);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
             }
