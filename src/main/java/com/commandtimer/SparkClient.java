package com.commandtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class SparkClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Random RND = new Random();

    public static final int IDLE = 0;
    public static final int DANCE = 1;
    public static final int CHEER = 2;
    public static final int SCARED = 3;
    public static final int SLEEP = 4;
    public static final int SAD = 5;
    public static final String[] MOODS = {"спокойна", "танцует", "радуется", "боится", "спит", "грустит"};
    private static final String[] PET_LINES = {"Мур! Приятно", "Хихи, щекотно", "Ещё, ещё!", "Ты лучший!"};

    public static class Data {
        public String name = "Искра";
        public long xp = 0;
        public float happy = 70f;
        public float energy = 80f;
        public int corner = 0;
        public boolean hud = true;
    }

    public static Data d = new Data();

    public static long cheerUntil;
    public static long scaredUntil;
    public static long flinchUntil;
    public static long petUntil;
    public static boolean night;
    public static boolean music;
    public static boolean thunder;
    public static String bubble = "";
    public static long bubbleUntil;
    public static final List<float[]> FX = new ArrayList<>();

    private static long nextSay;
    private static long petCd;
    private static long feedCd;
    private static boolean hungryNow;
    private static boolean greeted;
    private static boolean hasPos;
    private static int lastDone = -1;
    private static int lastLevel = -1;
    private static float lastHp = -1f;
    private static double lastX;
    private static double lastZ;
    private static double walk;
    private static int tickN;

    @Override
    public void onInitializeClient() {
        load();
        ClientTickEvents.END_CLIENT_TICK.register(SparkClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> save());
        HudRenderCallback.EVENT.register((ctx, tc) -> SparkHud.render(ctx));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("spark").executes(ctx -> {
                    MinecraftClient mc = ctx.getSource().getClient();
                    mc.send(() -> mc.setScreen(new SparkScreen()));
                    return Command.SINGLE_SUCCESS;
                })));
    }

    public static int level() {
        return (int) Math.sqrt(d.xp / 30.0) + 1;
    }

    public static int stage() {
        int l = level();
        return l < 3 ? 0 : l < 6 ? 1 : l < 10 ? 2 : l < 15 ? 3 : 4;
    }

    public static long xpForLevel(int l) {
        return 30L * (l - 1) * (l - 1);
    }

    public static int mood(long now) {
        if (now < scaredUntil || thunder) {
            return SCARED;
        }
        if (now < cheerUntil || now < petUntil) {
            return CHEER;
        }
        if (music) {
            return DANCE;
        }
        if (d.energy < 15f) {
            return SAD;
        }
        if (night) {
            return SLEEP;
        }
        return IDLE;
    }

    public static void say(String text, int ms) {
        bubble = text;
        bubbleUntil = System.currentTimeMillis() + ms;
    }

    private static void sayCd(String text, int ms) {
        long now = System.currentTimeMillis();
        if (now >= nextSay) {
            say(text, ms);
            nextSay = now + 3000;
        }
    }

    private static void addXp(long n) {
        d.xp += n;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(100f, v));
    }

    public static void pet() {
        long now = System.currentTimeMillis();
        if (now < petCd) {
            return;
        }
        petCd = now + 400;
        petUntil = now + 1500;
        d.happy = clamp(d.happy + 12f);
        addXp(1);
        hearts(6);
        say(PET_LINES[RND.nextInt(PET_LINES.length)], 2500);
    }

    public static void feed() {
        long now = System.currentTimeMillis();
        if (now < feedCd) {
            return;
        }
        feedCd = now + 800;
        cheerUntil = now + 1800;
        d.energy = clamp(d.energy + 30f);
        d.happy = clamp(d.happy + 8f);
        addXp(3);
        confetti(14);
        say("Вкусно! Спасибо!", 2500);
    }

    private static void confetti(int n) {
        int[] cols = {0xFF7EC8, 0xA77BFF, 0xFFE08A, 0x8FD3FF, 0x9AFFC0};
        for (int i = 0; i < n; i++) {
            FX.add(new float[]{(RND.nextFloat() - 0.5f) * 6f, -6f, (RND.nextFloat() - 0.5f) * 2.4f,
                    -1.2f - RND.nextFloat() * 1.8f, 50f + RND.nextFloat() * 30f, 0f, cols[RND.nextInt(cols.length)]});
        }
    }

    private static void hearts(int n) {
        for (int i = 0; i < n; i++) {
            FX.add(new float[]{(RND.nextFloat() - 0.5f) * 10f, -8f, (RND.nextFloat() - 0.5f) * 0.4f,
                    -0.6f - RND.nextFloat() * 0.4f, 45f, 1f, 0xFF5E9A});
        }
    }

    private static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null) {
            greeted = false;
            hasPos = false;
            lastHp = -1f;
            return;
        }
        long now = System.currentTimeMillis();
        tickN++;

        if (!greeted) {
            greeted = true;
            lastDone = MissionClient.DONE.size();
            lastLevel = level();
            say("Привет! Я соскучилась по тебе", 4000);
        }

        long tod = c.world.getTimeOfDay() % 24000L;
        boolean nightNow = tod >= 13000 && tod < 23000;
        if (nightNow && !night) {
            sayCd("Ночь... Мобы выходят, будь осторожен", 4500);
        } else if (!nightNow && night) {
            sayCd("Доброе утро!", 3500);
        }
        night = nightNow;
        thunder = c.world.isThundering();

        float hp = c.player.getHealth();
        if (lastHp >= 0f && hp < lastHp - 0.5f) {
            flinchUntil = now + 700;
            if (hp <= 6f) {
                scaredUntil = now + 5000;
                sayCd("Тебе нужно лечиться!", 3500);
            } else {
                sayCd("Ай! Осторожнее!", 2500);
            }
        }
        lastHp = hp;

        boolean hungry = c.player.getHungerManager().getFoodLevel() <= 6;
        if (hungry && !hungryNow) {
            sayCd("Ты проголодался, пора поесть", 3500);
        }
        hungryNow = hungry;

        boolean mus = MusicClient.playing && MusicClient.current != null;
        if (mus && !music) {
            sayCd("Музыка! Давай потанцуем!", 3500);
        }
        music = mus;

        int done = MissionClient.DONE.size();
        if (done > lastDone) {
            cheerUntil = now + 4500;
            addXp(40);
            confetti(40);
            say("Миссия выполнена! Ты молодец!", 4500);
        }
        lastDone = done;

        double px = c.player.getX();
        double pz = c.player.getZ();
        if (hasPos) {
            double dist = Math.hypot(px - lastX, pz - lastZ);
            if (dist < 20) {
                walk += dist;
                if (walk >= 50) {
                    addXp((long) (walk / 50));
                    walk %= 50;
                }
            }
        }
        lastX = px;
        lastZ = pz;
        hasPos = true;

        if (tickN % 20 == 0) {
            d.energy = clamp(d.energy - 1f / 90f);
            float dh = music ? 0.05f : -1f / 60f;
            if (d.energy < 20f) {
                dh -= 0.02f;
            }
            d.happy = clamp(d.happy + dh);
        }
        if (tickN % 1200 == 0) {
            addXp(music ? 2 : 1);
        }

        int lv = level();
        if (lastLevel >= 0 && lv > lastLevel) {
            cheerUntil = now + 5000;
            confetti(60);
            say("Я выросла! Теперь у меня уровень " + lv, 5000);
        }
        lastLevel = lv;

        Iterator<float[]> it = FX.iterator();
        while (it.hasNext()) {
            float[] p = it.next();
            p[0] += p[2];
            p[1] += p[3];
            if (p[5] < 0.5f) {
                p[3] += 0.12f;
            }
            p[4] -= 1f;
            if (p[4] <= 0f) {
                it.remove();
            }
        }

        if (tickN % 6000 == 0) {
            save();
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_spark.json");
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить питомца", e);
        }
    }

    private static void load() {
        Path f = file();
        if (!Files.exists(f)) {
            return;
        }
        try {
            Data x = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
            if (x != null) {
                if (x.name == null || x.name.isBlank()) {
                    x.name = "Искра";
                }
                d = x;
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить питомца", e);
        }
    }
          }
