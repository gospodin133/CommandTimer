package com.commandtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GuardClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Data {
        boolean panel = true;
        boolean warn = true;
        int pct = 15;
        boolean protect = true;
        List<String> mobs = new ArrayList<>();
        boolean hunger = true;
        int hungerLevel = 6;
        boolean light = true;
    }

    public static boolean panel = true;
    public static boolean warn = true;
    public static int pct = 15;
    public static boolean protect = true;
    public static boolean hunger = true;
    public static int hungerLevel = 6;
    public static boolean light = true;
    public static final List<String> MOBS = new ArrayList<>();

    public static String alertText = null;
    public static long alertStart = 0;
    public static int alertColor = 0xFFFFFFFF;

    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final Map<EquipmentSlot, Boolean> LOW = new HashMap<>();
    private static boolean hungryLast;
    private static int tickCount;

    @Override
    public void onInitializeClient() {
        MOBS.add("minecraft:villager");
        MOBS.add("minecraft:wandering_trader");
        MOBS.add("minecraft:iron_golem");
        load();

        ClientTickEvents.END_CLIENT_TICK.register(GuardClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> GuardHud.render(ctx));
        AttackEntityCallback.EVENT.register(GuardClient::onAttack);
    }

    private static ActionResult onAttack(PlayerEntity player, World world, Hand hand, Entity entity, EntityHitResult hit) {
        if (!world.isClient() || !protect) {
            return ActionResult.PASS;
        }
        String id = Registries.ENTITY_TYPE.getId(entity.getType()).toString();
        if (MOBS.contains(id)) {
            player.sendMessage(Text.literal("Защита: нельзя бить - " + entity.getType().getName().getString()), true);
            return ActionResult.FAIL;
        }
        return ActionResult.PASS;
    }

    private static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null) {
            LOW.clear();
            hungryLast = false;
            return;
        }
        if (++tickCount % 10 != 0) {
            return;
        }
        if (warn) {
            checkDurability(c);
        }
        if (hunger) {
            checkHunger(c);
        }
    }

    private static void checkDurability(MinecraftClient c) {
        for (EquipmentSlot slot : SLOTS) {
            ItemStack st = c.player.getEquippedStack(slot);
            boolean low = false;
            if (!st.isEmpty() && st.isDamageable() && st.getMaxDamage() > 0) {
                int left = st.getMaxDamage() - st.getDamage();
                low = left * 100 <= pct * st.getMaxDamage();
                if (low && !LOW.getOrDefault(slot, false)) {
                    alert("Мало прочности: " + st.getName().getString() + " (" + left + ")", 0xFFFF7777);
                    c.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.5f);
                }
            }
            LOW.put(slot, low);
        }
    }

    private static void checkHunger(MinecraftClient c) {
        boolean h = c.player.getHungerManager().getFoodLevel() <= hungerLevel;
        if (h && !hungryLast) {
            alert("Голод: пора поесть", 0xFFFFC857);
            c.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 0.8f);
        }
        hungryLast = h;
    }

    public static void alert(String text, int color) {
        alertText = text;
        alertStart = System.currentTimeMillis();
        alertColor = color;
    }

    public static boolean addMob(String id) {
        if (MOBS.contains(id)) {
            return false;
        }
        MOBS.add(id);
        save();
        return true;
    }

    public static String mobName(String id) {
        try {
            return Registries.ENTITY_TYPE.get(Identifier.of(id)).getName().getString();
        } catch (Exception e) {
            return id;
        }
    }

    public static List<EntityType<?>> searchMobs(String query) {
        List<EntityType<?>> exact = new ArrayList<>();
        List<EntityType<?>> rest = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return exact;
        }
        String stem = q.length() > 4 ? q.substring(0, q.length() - 1) : q;
        for (EntityType<?> t : Registries.ENTITY_TYPE) {
            if (t == EntityType.PLAYER) {
                continue;
            }
            String name = t.getName().getString().toLowerCase(Locale.ROOT);
            String path = Registries.ENTITY_TYPE.getId(t).getPath();
            if (name.contains(q) || path.contains(q)) {
                exact.add(t);
            } else if (name.contains(stem)) {
                rest.add(t);
            }
        }
        Comparator<EntityType<?>> byLen = Comparator.comparingInt((EntityType<?> t) -> t.getName().getString().length());
        exact.sort(byLen);
        rest.sort(byLen);
        exact.addAll(rest);
        return exact;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_guard.json");
    }

    public static void save() {
        try {
            Data d = new Data();
            d.panel = panel;
            d.warn = warn;
            d.pct = pct;
            d.protect = protect;
            d.mobs = MOBS;
            d.hunger = hunger;
            d.hungerLevel = hungerLevel;
            d.light = light;
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить настройки стража", e);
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
            panel = d.panel;
            warn = d.warn;
            pct = d.pct;
            protect = d.protect;
            hunger = d.hunger;
            hungerLevel = d.hungerLevel;
            light = d.light;
            if (d.mobs != null) {
                MOBS.clear();
                MOBS.addAll(d.mobs);
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить настройки стража", e);
        }
    }
                }
