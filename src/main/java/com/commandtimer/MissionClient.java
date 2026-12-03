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
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class MissionClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class Mission {
        public String blockId;
        public int target;
        public int progress;
        public long ticks;
        public transient float shown;
        public transient long born = System.currentTimeMillis();
        public transient long hit;

        public Mission(String blockId, int target) {
            this.blockId = blockId;
            this.target = target;
        }
    }

    public static class Done {
        public String blockId;
        public int target;
        public long ticks;

        public Done(String blockId, int target, long ticks) {
            this.blockId = blockId;
            this.target = target;
            this.ticks = ticks;
        }
    }

    private static class Data {
        List<Mission> active = new ArrayList<>();
        List<Done> done = new ArrayList<>();
    }

    public static final List<Mission> ACTIVE = new ArrayList<>();
    public static final List<Done> DONE = new ArrayList<>();

    public static ItemStack bannerStack = ItemStack.EMPTY;
    public static String bannerName = null;
    public static long bannerStart = 0;

    private static BlockPos pendingPos;
    private static Block pendingBlock;
    private static boolean dirty;
    private static int saveTimer;

    @Override
    public void onInitializeClient() {
        load();

        ClientTickEvents.START_CLIENT_TICK.register(MissionClient::tickStart);
        ClientTickEvents.END_CLIENT_TICK.register(MissionClient::tickEnd);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
        HudRenderCallback.EVENT.register((context, tickCounter) -> MissionHud.render(context));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("missions").executes(ctx -> {
                    MinecraftClient mc = ctx.getSource().getClient();
                    mc.send(() -> mc.setScreen(new MissionScreen()));
                    return Command.SINGLE_SUCCESS;
                })));
    }

    private static void tickStart(MinecraftClient c) {
        pendingPos = null;
        pendingBlock = null;
        if (ACTIVE.isEmpty() || c.world == null || c.player == null) {
            return;
        }
        if (!c.options.attackKey.isPressed()) {
            return;
        }
        if (c.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            pendingPos = hit.getBlockPos();
            pendingBlock = c.world.getBlockState(pendingPos).getBlock();
        }
    }

    private static void tickEnd(MinecraftClient c) {
        if (c.world == null || c.player == null || ACTIVE.isEmpty()) {
            pendingPos = null;
            pendingBlock = null;
            return;
        }
        for (Mission m : ACTIVE) {
            m.ticks++;
        }
        if (pendingPos != null && pendingBlock != null && !pendingBlock.getDefaultState().isAir()) {
            Block now = c.world.getBlockState(pendingPos).getBlock();
            if (now != pendingBlock) {
                onBroken(c, pendingBlock);
            }
        }
        pendingPos = null;
        pendingBlock = null;

        if (dirty && ++saveTimer >= 600) {
            save();
            saveTimer = 0;
        }
    }

    private static void onBroken(MinecraftClient c, Block block) {
        String id = Registries.BLOCK.getId(block).toString();
        boolean finished = false;
        Iterator<Mission> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Mission m = it.next();
            if (!m.blockId.equals(id)) {
                continue;
            }
            m.progress++;
            m.hit = System.currentTimeMillis();
            if (m.progress >= m.target) {
                it.remove();
                DONE.add(0, new Done(m.blockId, m.target, m.ticks));
                complete(c, block);
                finished = true;
            }
        }
        dirty = true;
        if (finished) {
            save();
        }
    }

    private static void complete(MinecraftClient c, Block block) {
        ItemStack stack = new ItemStack(block.asItem());
        if (stack.isEmpty()) {
            stack = new ItemStack(Items.TOTEM_OF_UNDYING);
        }
        bannerStack = stack;
        bannerName = block.getName().getString();
        bannerStart = System.currentTimeMillis();

        c.player.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.0f, 1.0f);
        c.player.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 1.0f, 1.1f);
        c.gameRenderer.showFloatingItem(stack);
    }

    public static void add(Block block, int target) {
        ACTIVE.add(new Mission(Registries.BLOCK.getId(block).toString(), target));
        save();
    }

    public static Block blockOf(String id) {
        try {
            return Registries.BLOCK.get(Identifier.of(id));
        } catch (Exception e) {
            return Blocks.AIR;
        }
    }

    public static ItemStack iconOf(String id) {
        ItemStack s = new ItemStack(blockOf(id).asItem());
        return s.isEmpty() ? new ItemStack(Items.BARRIER) : s;
    }

    public static String formatDuration(long ticks) {
        long s = ticks / 20;
        if (s < 60) {
            return s + " с";
        }
        if (s < 3600) {
            return (s / 60) + " мин " + (s % 60) + " с";
        }
        return (s / 3600) + " ч " + ((s % 3600) / 60) + " мин";
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_missions.json");
    }

    public static void save() {
        try {
            Data d = new Data();
            d.active = ACTIVE;
            d.done = DONE;
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
            dirty = false;
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить миссии", e);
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
            long now = System.currentTimeMillis();
            if (d.active != null) {
                for (Mission m : d.active) {
                    if (m == null || m.blockId == null || m.target < 1) {
                        continue;
                    }
                    m.born = now;
                    m.shown = Math.min(1f, m.progress / (float) m.target);
                    ACTIVE.add(m);
                }
            }
            if (d.done != null) {
                for (Done x : d.done) {
                    if (x != null && x.blockId != null) {
                        DONE.add(x);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить миссии", e);
        }
    }
            }
