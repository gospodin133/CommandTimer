package com.commandtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class MacroClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().create();

    public static final int IDLE = 0;
    public static final int COUNT = 1;
    public static final int REC = 2;
    public static final int PLAY = 3;

    public static class Rec {
        public String name;
        public String dim;
        public double x;
        public double y;
        public double z;
        public int n;
        public int[] keys;
        public float[] yaw;
        public float[] pitch;
    }

    private static class Data {
        List<Rec> recs = new ArrayList<>();
        boolean stopOnHurt = true;
    }

    public static final List<Rec> RECS = new ArrayList<>();
    public static boolean stopOnHurt = true;
    public static int state = IDLE;
    public static int pending;
    public static int countdown;
    public static Rec playing;
    public static int pos;
    public static String status = "";
    public static int selected = -1;

    private static final List<Integer> K_BUF = new ArrayList<>();
    private static final List<Float> Y_BUF = new ArrayList<>();
    private static final List<Float> P_BUF = new ArrayList<>();
    private static double sx;
    private static double sy;
    private static double sz;
    private static String sdim = "";
    private static int lastKeys;
    private static int pauseTicks;
    private static float lastHp = -1f;
    private static KeyBinding stopKey;

    @Override
    public void onInitializeClient() {
        load();

        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("commandtimer", "macro"));
        stopKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.commandtimer.macro_stop", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, cat));

        ClientTickEvents.START_CLIENT_TICK.register(MacroClient::tickStart);
        ClientTickEvents.END_CLIENT_TICK.register(MacroClient::tickEnd);
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> save());
        HudRenderCallback.EVENT.register((ctx, tc) -> drawHud(ctx));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("macro")
                        .executes(ctx -> {
                            MinecraftClient mc = ctx.getSource().getClient();
                            mc.send(() -> mc.setScreen(new MacroScreen()));
                            return Command.SINGLE_SUCCESS;
                        })
                        .then(ClientCommandManager.literal("stop").executes(ctx -> {
                            MinecraftClient mc = ctx.getSource().getClient();
                            mc.send(() -> stopAction(mc));
                            return Command.SINGLE_SUCCESS;
                        }))));
    }

    private static KeyBinding[] binds(GameOptions o) {
        return new KeyBinding[]{o.forwardKey, o.backKey, o.leftKey, o.rightKey, o.jumpKey,
                o.sneakKey, o.sprintKey, o.attackKey, o.useKey};
    }

    // ---------- управление ----------

    public static void beginRecord(MinecraftClient c) {
        if (state != IDLE || c.player == null) {
            return;
        }
        pending = REC;
        countdown = 60;
        state = COUNT;
        status = "";
        c.setScreen(null);
    }

    public static void beginPlay(MinecraftClient c, Rec r) {
        if (state != IDLE || r == null || c.player == null || c.world == null) {
            return;
        }
        double dist = Math.sqrt(c.player.squaredDistanceTo(r.x, r.y, r.z));
        if (!StorageClient.dimOf(c).equals(r.dim) || dist > 5.0) {
            status = "Встань на старт: " + (int) r.x + " " + (int) r.y + " " + (int) r.z
                    + " (сейчас далеко: " + (int) dist + " бл.)";
            return;
        }
        playing = r;
        pending = PLAY;
        countdown = 60;
        state = COUNT;
        status = "";
        c.setScreen(null);
    }

    public static void stopAction(MinecraftClient c) {
        if (state == REC) {
            finishRecord(c);
        } else if (state == COUNT || state == PLAY) {
            abort(c, "Остановлено");
        }
    }

    private static void abort(MinecraftClient c, String reason) {
        releaseAll(c);
        state = IDLE;
        playing = null;
        status = reason;
    }

    public static void finishRecord(MinecraftClient c) {
        int n = K_BUF.size();
        state = IDLE;
        if (n < 10) {
            status = "Запись слишком короткая, не сохранена";
            return;
        }
        Rec r = new Rec();
        int num = RECS.size() + 1;
        String name = "Запись " + num;
        boolean clash = true;
        while (clash) {
            clash = false;
            for (Rec o : RECS) {
                if (o.name.equals(name)) {
                    num++;
                    name = "Запись " + num;
                    clash = true;
                    break;
                }
            }
        }
        r.name = name;
        r.dim = sdim;
        r.x = sx;
        r.y = sy;
        r.z = sz;
        r.n = n;
        r.keys = new int[n];
        r.yaw = new float[n];
        r.pitch = new float[n];
        for (int i = 0; i < n; i++) {
            r.keys[i] = K_BUF.get(i);
            r.yaw[i] = Y_BUF.get(i);
            r.pitch[i] = P_BUF.get(i);
        }
        RECS.add(r);
        selected = RECS.size() - 1;
        save();
        status = "Сохранено: " + r.name + " (" + String.format("%.1f", n / 20f) + " с)";
        c.setScreen(new MacroScreen());
    }

    private static void releaseAll(MinecraftClient c) {
        if (c.options != null) {
            for (KeyBinding kb : binds(c.options)) {
                kb.setPressed(false);
            }
        }
        lastKeys = 0;
    }

    // ---------- тики ----------

    private static void tickStart(MinecraftClient c) {
        if (c.player == null || c.world == null) {
            if (state != IDLE) {
                state = IDLE;
                playing = null;
                lastKeys = 0;
            }
            lastHp = -1f;
            return;
        }

        if (state == COUNT) {
            if (c.currentScreen != null) {
                return;
            }
            if (--countdown > 0) {
                return;
            }
            lastHp = c.player.getHealth();
            pauseTicks = 0;
            if (pending == REC) {
                K_BUF.clear();
                Y_BUF.clear();
                P_BUF.clear();
                sx = c.player.getX();
                sy = c.player.getY();
                sz = c.player.getZ();
                sdim = StorageClient.dimOf(c);
                state = REC;
            } else {
                pos = 0;
                lastKeys = 0;
                state = PLAY;
            }
            return;
        }

        if (state == REC) {
            if (c.currentScreen != null) {
                return;
            }
            int k = 0;
            KeyBinding[] b = binds(c.options);
            for (int i = 0; i < b.length; i++) {
                if (b[i].isPressed()) {
                    k |= 1 << i;
                }
            }
            K_BUF.add(k);
            Y_BUF.add(c.player.getYaw());
            P_BUF.add(c.player.getPitch());
            return;
        }

        if (state == PLAY && playing != null) {
            if (c.currentScreen != null) {
                if (++pauseTicks > 600) {
                    pauseTicks = 0;
                    abort(c, "Остановлено: окно открыто слишком долго");
                }
                return;
            }
            pauseTicks = 0;

            float hp = c.player.getHealth();
            if (stopOnHurt && lastHp >= 0f && hp < lastHp - 0.4f) {
                abort(c, "Остановлено: ты получил урон");
                return;
            }
            lastHp = hp;

            int k = playing.keys[pos];
            KeyBinding[] b = binds(c.options);
            for (int i = 0; i < b.length; i++) {
                boolean now = (k & (1 << i)) != 0;
                boolean was = (lastKeys & (1 << i)) != 0;
                if (now) {
                    b[i].setPressed(true);
                    if (!was) {
                        KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(b[i]));
                    }
                } else if (was) {
                    b[i].setPressed(false);
                }
            }
            lastKeys = k;
            c.player.setYaw(playing.yaw[pos]);
            c.player.setPitch(playing.pitch[pos]);

            pos++;
            if (pos >= playing.n) {
                String nm = playing.name;
                releaseAll(c);
                state = IDLE;
                playing = null;
                status = "Готово: " + nm;
            }
        }
    }

    private static void tickEnd(MinecraftClient c) {
        while (stopKey.wasPressed()) {
            if (state != IDLE) {
                stopAction(c);
            }
        }
    }

    // ---------- интерфейс на экране ----------

    private static void drawHud(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (state == IDLE || c.options.hudHidden || c.player == null) {
            return;
        }
        String text;
        int col;
        if (state == COUNT) {
            text = (pending == REC ? "Запись" : "Воспроизведение") + " через " + (countdown / 20 + 1);
            col = 0xFFFFC857;
        } else if (state == REC) {
            text = "[REC] " + String.format("%.1f", K_BUF.size() / 20f) + " с   (G - закончить)";
            col = 0xFFFF5555;
        } else {
            int pct = playing == null || playing.n == 0 ? 100 : pos * 100 / playing.n;
            text = ">> " + (playing == null ? "" : playing.name) + " " + pct + "%   (G - стоп)";
            col = 0xFF66FF99;
        }
        int w = ctx.getScaledWindowWidth();
        int tw = c.textRenderer.getWidth(text);
        int x = w / 2 - tw / 2 - 8;
        MusicHud.rounded(ctx, x, 50, tw + 16, 16, 0xFF000000 | (col & 0xFFFFFF));
        MusicHud.rounded(ctx, x + 1, 51, tw + 14, 14, 0xF0140A30);
        ctx.drawCenteredTextWithShadow(c.textRenderer, net.minecraft.text.Text.literal(text), w / 2, 54, col);
    }

    // ---------- сохранение ----------

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_macros.json");
    }

    public static void save() {
        try {
            Data d = new Data();
            d.recs = RECS;
            d.stopOnHurt = stopOnHurt;
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить макросы", e);
        }
    }

    private static void load() {
        Path f = file();
        if (!Files.exists(f)) {
            return;
        }
        try {
            Data d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
            if (d == null) {
                return;
            }
            stopOnHurt = d.stopOnHurt;
            if (d.recs != null) {
                for (Rec r : d.recs) {
                    if (r != null && r.name != null && r.keys != null && r.yaw != null && r.pitch != null
                            && r.n > 0 && r.keys.length >= r.n && r.yaw.length >= r.n && r.pitch.length >= r.n) {
                        RECS.add(r);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить макросы", e);
        }
    }
    }
