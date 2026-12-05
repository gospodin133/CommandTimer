package com.commandtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MinerClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Set<String> SILK_DEFAULT = Set.of(
            "ice", "packed_ice", "blue_ice", "ender_chest", "bookshelf",
            "sea_lantern", "glowstone", "mycelium", "podzol");

    public static class Rule {
        public String block;
        public int mode;

        public Rule(String block, int mode) {
            this.block = block;
            this.mode = mode;
        }
    }

    public static class Junk {
        public String item;
        public int keep;

        public Junk(String item, int keep) {
            this.item = item;
            this.keep = keep;
        }
    }

    private static class Data {
        boolean autoTool = true;
        boolean restoreSlot = true;
        boolean defaults = true;
        boolean autoTrash = false;
        boolean onlyFull = false;
        List<Rule> rules = new ArrayList<>();
        List<Junk> junk = new ArrayList<>();
    }

    public static boolean autoTool = true;
    public static boolean restoreSlot = true;
    public static boolean defaults = true;
    public static boolean autoTrash = false;
    public static boolean onlyFull = false;
    public static final List<Rule> RULES = new ArrayList<>();
    public static final List<Junk> JUNK = new ArrayList<>();

    private static int prevSlot = -1;
    private static int idle;
    private static int trashTimer;

    @Override
    public void onInitializeClient() {
        JUNK.add(new Junk("minecraft:cobblestone", 64));
        JUNK.add(new Junk("minecraft:cobbled_deepslate", 0));
        JUNK.add(new Junk("minecraft:dirt", 0));
        JUNK.add(new Junk("minecraft:gravel", 0));
        JUNK.add(new Junk("minecraft:andesite", 0));
        JUNK.add(new Junk("minecraft:diorite", 0));
        JUNK.add(new Junk("minecraft:granite", 0));
        JUNK.add(new Junk("minecraft:tuff", 0));
        load();

        ClientTickEvents.START_CLIENT_TICK.register(MinerClient::toolTick);
        ClientTickEvents.END_CLIENT_TICK.register(MinerClient::trashTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
    }

    // ---------- авто-инструмент ----------

    private static void toolTick(MinecraftClient c) {
        if (!autoTool || c.player == null || c.world == null || c.currentScreen != null || c.player.isCreative()) {
            prevSlot = -1;
            idle = 0;
            return;
        }
        if (c.options.attackKey.isPressed()
                && c.crosshairTarget instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            idle = 0;
            BlockState state = c.world.getBlockState(hit.getBlockPos());
            if (state.isAir()) {
                return;
            }
            PlayerInventory inv = c.player.getInventory();
            int best = bestSlot(inv, state, modeFor(state));
            int cur = inv.getSelectedSlot();
            if (best >= 0 && best != cur) {
                if (prevSlot < 0) {
                    prevSlot = cur;
                }
                inv.setSelectedSlot(best);
            }
        } else if (prevSlot >= 0) {
            if (++idle >= 10) {
                if (restoreSlot) {
                    c.player.getInventory().setSelectedSlot(prevSlot);
                }
                prevSlot = -1;
                idle = 0;
            }
        }
    }

    private static int modeFor(BlockState state) {
        String id = Registries.BLOCK.getId(state.getBlock()).toString();
        for (Rule r : RULES) {
            if (r.block.equals(id)) {
                return r.mode;
            }
        }
        if (!defaults) {
            return 0;
        }
        String path = id.substring(id.indexOf(':') + 1);
        if (path.endsWith("_ore")) {
            return 2;
        }
        if (SILK_DEFAULT.contains(path) || path.endsWith("glass") || path.endsWith("glass_pane")) {
            return 1;
        }
        return 0;
    }

    private static int bestSlot(PlayerInventory inv, BlockState state, int mode) {
        boolean needTool = state.isToolRequired();
        int cur = inv.getSelectedSlot();
        int best = -1;
        double bestScore = -1e18;
        for (int i = 0; i < 9; i++) {
            double score = score(inv.getStack(i), state, mode, needTool);
            if (i == cur) {
                score += 0.01;
            }
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    private static double score(ItemStack s, BlockState state, int mode, boolean needTool) {
        double speed = s.getMiningSpeedMultiplier(state);
        if (speed > 1.0) {
            int eff = level(s, Enchantments.EFFICIENCY);
            if (eff > 0) {
                speed += eff * eff + 1;
            }
        }
        boolean suitable = !needTool || s.isSuitableFor(state);
        if (!suitable) {
            return speed * 0.01 - 100;
        }
        double score = speed;
        int silk = level(s, Enchantments.SILK_TOUCH);
        int fortune = level(s, Enchantments.FORTUNE);
        if (mode == 1 && silk > 0) {
            score += 10000;
        } else if (mode == 2) {
            score += fortune * 1000;
            if (silk > 0) {
                score -= 5000;
            }
        }
        if (s.isDamageable() && s.getMaxDamage() - s.getDamage() <= 2) {
            score -= 20000;
        }
        return score;
    }

    private static int level(ItemStack s, RegistryKey<Enchantment> key) {
        if (s.isEmpty()) {
            return 0;
        }
        ItemEnchantmentsComponent comp = s.getEnchantments();
        for (RegistryEntry<Enchantment> e : comp.getEnchantments()) {
            if (e.matchesKey(key)) {
                return comp.getLevel(e);
            }
        }
        return 0;
    }

    // ---------- авто-мусор ----------

    private static boolean plain(ItemStack s) {
        return s.getEnchantments().isEmpty() && s.get(DataComponentTypes.CUSTOM_NAME) == null;
    }

    private static void trashTick(MinecraftClient c) {
        if (!autoTrash || JUNK.isEmpty() || c.player == null || c.world == null
                || c.currentScreen != null || c.interactionManager == null) {
            return;
        }
        if (++trashTimer < 8) {
            return;
        }
        trashTimer = 0;

        PlayerInventory inv = c.player.getInventory();
        if (onlyFull) {
            int free = 0;
            for (int i = 0; i < 36; i++) {
                if (inv.getStack(i).isEmpty()) {
                    free++;
                }
            }
            if (free > 3) {
                return;
            }
        }

        for (Junk j : JUNK) {
            Item item = AutoTradeClient.itemOf(j.item);
            int total = 0;
            for (int i = 0; i < 36; i++) {
                ItemStack s = inv.getStack(i);
                if (s.getItem() == item && plain(s)) {
                    total += s.getCount();
                }
            }
            if (total <= j.keep) {
                continue;
            }
            int bestIdx = -1;
            int bestCount = 0;
            for (int i = 0; i < 36; i++) {
                ItemStack s = inv.getStack(i);
                if (s.getItem() != item || !plain(s)) {
                    continue;
                }
                if (total - s.getCount() >= j.keep && (bestIdx < 0 || s.getCount() < bestCount)) {
                    bestIdx = i;
                    bestCount = s.getCount();
                }
            }
            if (bestIdx >= 0) {
                int slot = bestIdx < 9 ? 36 + bestIdx : bestIdx;
                c.interactionManager.clickSlot(c.player.playerScreenHandler.syncId, slot, 1,
                        SlotActionType.THROW, c.player);
                return;
            }
        }
    }

    // ---------- данные и поиск ----------

    public static boolean addRule(Block b, int mode) {
        String id = Registries.BLOCK.getId(b).toString();
        for (Rule r : RULES) {
            if (r.block.equals(id)) {
                return false;
            }
        }
        RULES.add(new Rule(id, mode));
        save();
        return true;
    }

    public static boolean addJunk(Item it) {
        String id = AutoTradeClient.idOf(it);
        for (Junk j : JUNK) {
            if (j.item.equals(id)) {
                return false;
            }
        }
        JUNK.add(new Junk(id, 0));
        save();
        return true;
    }

    public static Block blockOf(String id) {
        try {
            return Registries.BLOCK.get(Identifier.of(id));
        } catch (Exception e) {
            return Blocks.AIR;
        }
    }

    public static List<Block> searchBlocks(String query) {
        List<Block> exact = new ArrayList<>();
        List<Block> rest = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return exact;
        }
        String stem = q.length() > 4 ? q.substring(0, q.length() - 1) : q;
        for (Block b : Registries.BLOCK) {
            if (b.asItem() == Items.AIR) {
                continue;
            }
            String name = b.getName().getString().toLowerCase(Locale.ROOT);
            String path = Registries.BLOCK.getId(b).getPath();
            if (name.contains(q) || path.contains(q)) {
                exact.add(b);
            } else if (name.contains(stem)) {
                rest.add(b);
            }
        }
        Comparator<Block> byLen = Comparator.comparingInt(b -> b.getName().getString().length());
        exact.sort(byLen);
        rest.sort(byLen);
        exact.addAll(rest);
        return exact;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_miner.json");
    }

    public static void save() {
        try {
            Data d = new Data();
            d.autoTool = autoTool;
            d.restoreSlot = restoreSlot;
            d.defaults = defaults;
            d.autoTrash = autoTrash;
            d.onlyFull = onlyFull;
            d.rules = RULES;
            d.junk = JUNK;
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить настройки шахтёра", e);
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
            autoTool = d.autoTool;
            restoreSlot = d.restoreSlot;
            defaults = d.defaults;
            autoTrash = d.autoTrash;
            onlyFull = d.onlyFull;
            if (d.rules != null) {
                RULES.clear();
                for (Rule r : d.rules) {
                    if (r != null && r.block != null) {
                        RULES.add(r);
                    }
                }
            }
            if (d.junk != null) {
                JUNK.clear();
                for (Junk j : d.junk) {
                    if (j != null && j.item != null) {
                        JUNK.add(j);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить настройки шахтёра", e);
        }
    }
}
