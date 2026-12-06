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
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.InputUtil;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

public class FxClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Random RND = new Random();

    public static final String[] AURA_NAMES = {"Сакура", "Снег", "Звёзды", "Сердца", "Ноты", "Руны"};
    public static final String[] MODE_NAMES = {"Вокруг", "Кольцо", "След"};
    public static final String[] OVERLAY_NAMES = {"Сакура", "Снег", "Звёзды"};
    public static final String[] VIG_NAMES = {"Фиолет.", "Чёрная", "Розовая", "Синяя"};
    public static final int[] ZOOMS = {45, 35, 30};

    private static final ParticleEffect[] TYPES = {
            ParticleTypes.CHERRY_LEAVES, ParticleTypes.SNOWFLAKE, ParticleTypes.END_ROD,
            ParticleTypes.HEART, ParticleTypes.NOTE, ParticleTypes.ENCHANT
    };

    public static class Data {
        public boolean auraOn = true;
        public int auraType = 0;
        public int auraMode = 0;
        public int auraDensity = 2;
        public boolean overlayOn = false;
        public int overlayType = 0;
        public int overlayAmount = 2;
        public boolean vignetteOn = false;
        public int vigColor = 0;
        public int vigStrength = 2;
        public boolean lowHp = true;
        public boolean cinema = false;
        public boolean grid = false;
        public int zoomLevel = 1;
    }

    public static Data cfg = new Data();

    private static KeyBinding zoomKey;
    private static boolean zooming;
    private static int origFov;
    private static double curFov;
    private static int tickN;

    @Override
    public void onInitializeClient() {
        load();

        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("commandtimer", "fx"));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.commandtimer.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, cat));

        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            zoomTick(c);
            auraTick(c);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> {
            if (zooming) {
                c.options.getFov().setValue(origFov);
                zooming = false;
            }
            save();
        });
        HudRenderCallback.EVENT.register((ctx, tc) -> FxHud.render(ctx));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("fx").executes(ctx -> {
                    MinecraftClient mc = ctx.getSource().getClient();
                    mc.send(() -> mc.setScreen(new FxScreen()));
                    return Command.SINGLE_SUCCESS;
                })));
    }

    private static void zoomTick(MinecraftClient c) {
        if (c.player == null) {
            return;
        }
        SimpleOption<Integer> fov = c.options.getFov();
        boolean held = zoomKey.isPressed() && c.currentScreen == null;
        if (held && !zooming) {
            zooming = true;
            origFov = fov.getValue();
            curFov = origFov;
        }
        if (!zooming) {
            return;
        }
        int level = Math.max(0, Math.min(ZOOMS.length - 1, cfg.zoomLevel));
        double target = held ? Math.min(origFov, ZOOMS[level]) : origFov;
        curFov += (target - curFov) * 0.3;
        if (!held && Math.abs(curFov - origFov) < 0.6) {
            fov.setValue(origFov);
            zooming = false;
            return;
        }
        fov.setValue((int) Math.round(curFov));
    }

    private static void auraTick(MinecraftClient c) {
        if (!cfg.auraOn || c.world == null || c.player == null || c.isPaused()) {
            return;
        }
        tickN++;
        if (tickN % 3 != 0) {
            return;
        }
        ClientPlayerEntity p = c.player;
        double px = p.getX();
        double py = p.getY();
        double pz = p.getZ();
        int n = Math.max(1, Math.min(5, cfg.auraDensity));
        ParticleEffect eff = TYPES[Math.max(0, Math.min(TYPES.length - 1, cfg.auraType))];
        boolean falling = cfg.auraType <= 1;

        for (int i = 0; i < n; i++) {
            double x;
            double y;
            double z;
            double vx = 0;
            double vy = falling ? -0.02 : 0.015;
            double vz = 0;
            if (cfg.auraMode == 1) {
                double a = tickN * 0.09 + i * (Math.PI * 2 / n);
                x = px + Math.cos(a) * 1.1;
                z = pz + Math.sin(a) * 1.1;
                y = py + 1.0 + Math.sin(tickN * 0.05 + i) * 0.5;
                vx = -Math.sin(a) * 0.02;
                vz = Math.cos(a) * 0.02;
                vy = 0;
            } else if (cfg.auraMode == 2) {
                if (p.getVelocity().horizontalLengthSquared() < 0.003) {
                    continue;
                }
                x = px + (RND.nextDouble() - 0.5) * 0.6;
                z = pz + (RND.nextDouble() - 0.5) * 0.6;
                y = py + 0.1 + RND.nextDouble() * 0.3;
                vy = 0.02;
            } else {
                double a = RND.nextDouble() * Math.PI * 2;
                double rad = 0.6 + RND.nextDouble() * 1.6;
                x = px + Math.cos(a) * rad;
                z = pz + Math.sin(a) * rad;
                y = py + 0.2 + RND.nextDouble() * 2.4;
            }
            c.world.addParticleClient(eff, x, y, z, vx, vy, vz);
        }
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_fx.json");
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(cfg), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить эффекты", e);
        }
    }

    private static void load() {
        Path f = file();
        if (!Files.exists(f)) {
            return;
        }
        try {
            Data d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
            if (d != null) {
                cfg = d;
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить эффекты", e);
        }
    }
}
