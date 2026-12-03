package com.commandtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.text.Text;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class StorageClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class Box {
        public String dim;
        public int x;
        public int y;
        public int z;
        public String kind = "minecraft:chest";
        public int slots;
        public int used;
        public long seen;
        public Map<String, Integer> items = new HashMap<>();
    }

    public static class Hit {
        public final Box box;
        public final int total;
        public final String icon;
        public final double dist;

        public Hit(Box box, int total, String icon, double dist) {
            this.box = box;
            this.total = total;
            this.icon = icon;
            this.dist = dist;
        }
    }

    private static class Data {
        List<Box> boxes = new ArrayList<>();
        boolean fitHint = true;
    }

    public static final List<Box> BOXES = new ArrayList<>();
    public static final Set<String> VISITED = new HashSet<>();
    public static List<Hit> HITS = new ArrayList<>();
    public static String query = "";
    public static boolean fitHint = true;

    private static final Map<String, String> NAMES = new HashMap<>();

    private static String loadedKey;
    private static boolean dirty;
    private static int saveTimer;
    private static int cleanTimer;
    private static int hitTimer;
    private static Screen prevScreen;
    private static Box openBox;
    private static int openSig;
    private static int openTicks;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(StorageClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
        HudRenderCallback.EVENT.register((ctx, tickCounter) -> StorageHud.render(ctx));

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof GenericContainerScreen gs) {
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) ->
                        StorageHud.renderSlots(ctx, client, gs));
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("find")
                        .executes(ctx -> {
                            clearQuery();
                            ctx.getSource().sendFeedback(Text.literal("Поиск сброшен"));
                            return Command.SINGLE_SUCCESS;
                        })
                        .then(ClientCommandManager.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    setQuery(StringArgumentType.getString(ctx, "text"));
                                    report(ctx.getSource(), ctx.getSource().getClient());
                                    return Command.SINGLE_SUCCESS;
                                }))));
    }

    private static void report(FabricClientCommandSource src, MinecraftClient c) {
        List<Hit> hits = search(c, query);
        if (hits.isEmpty()) {
            src.sendFeedback(Text.literal("В запомненных контейнерах нет: " + query));
            return;
        }
        int total = 0;
        for (Hit h : hits) {
            total += h.total;
        }
        Hit n = hits.get(0);
        String where = n.dist == Double.MAX_VALUE ? "в другом измерении" : (int) n.dist + " м";
        src.sendFeedback(Text.literal("Найдено " + total + " шт. в контейнерах: " + hits.size()
                + ". Ближайший: " + n.box.x + " " + n.box.y + " " + n.box.z + " (" + where + ")"));
    }

    private static void tick(MinecraftClient c) {
        String key = (c.world == null || c.player == null) ? null : serverKey(c);
        if (!Objects.equals(key, loadedKey)) {
            if (loadedKey != null) {
                save();
            }
            BOXES.clear();
            VISITED.clear();
            HITS = new ArrayList<>();
            query = "";
            openBox = null;
            loadedKey = key;
            if (key != null) {
                load();
            }
        }
        if (c.world == null || c.player == null) {
            prevScreen = null;
            return;
        }

        Screen cur = c.currentScreen;
        if (cur != prevScreen) {
            if (cur instanceof GenericContainerScreen) {
                onOpen(c);
            } else if (prevScreen instanceof GenericContainerScreen) {
                onClose();
            }
            prevScreen = cur;
        }
        if (cur instanceof GenericContainerScreen gs && openBox != null) {
            openTicks++;
            snapshot(gs);
        }

        if (!query.isEmpty() && ++hitTimer >= 10) {
            hitTimer = 0;
            refreshHits();
        }
        if (dirty && ++saveTimer >= 300) {
            saveTimer = 0;
            save();
        }
        if (++cleanTimer >= 100) {
            cleanTimer = 0;
            cleanup(c);
        }
    }

    private static void onOpen(MinecraftClient c) {
        openBox = null;
        if (!(c.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!(c.world.getBlockEntity(pos) instanceof Inventory)) {
            return;
        }
        BlockState st = c.world.getBlockState(pos);
        BlockPos keyPos = pos;
        if (st.getBlock() instanceof ChestBlock && st.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.offset(ChestBlock.getFacing(st));
            if (other.getX() < pos.getX() || (other.getX() == pos.getX() && other.getZ() < pos.getZ())) {
                keyPos = other;
            }
        }
        String dim = dimOf(c);
        Box found = null;
        for (Box b : BOXES) {
            if (b.dim.equals(dim) && b.x == keyPos.getX() && b.y == keyPos.getY() && b.z == keyPos.getZ()) {
                found = b;
                break;
            }
        }
        if (found == null) {
            found = new Box();
            found.dim = dim;
            found.x = keyPos.getX();
            found.y = keyPos.getY();
            found.z = keyPos.getZ();
            BOXES.add(found);
        }
        found.kind = Registries.BLOCK.getId(st.getBlock()).toString();
        openBox = found;
        openSig = Integer.MIN_VALUE;
        openTicks = 0;
        VISITED.add(keyOf(found));
    }

    private static void onClose() {
        openBox = null;
        if (dirty) {
            save();
        }
        refreshHits();
    }

    private static void snapshot(GenericContainerScreen gs) {
        GenericContainerScreenHandler h = gs.getScreenHandler();
        int n = h.getRows() * 9;
        Map<String, Integer> items = new HashMap<>();
        int used = 0;
        int sig = 17;
        for (int i = 0; i < n; i++) {
            ItemStack s = h.getSlot(i).getStack();
            if (s.isEmpty()) {
                sig = sig * 31;
                continue;
            }
            used++;
            String id = Registries.ITEM.getId(s.getItem()).toString();
            items.merge(id, s.getCount(), Integer::sum);
            sig = sig * 31 + id.hashCode() * 7 + s.getCount();
        }
        if (used == 0 && openTicks < 8) {
            return;
        }
        if (sig == openSig) {
            return;
        }
        openSig = sig;
        openBox.items = items;
        openBox.slots = n;
        openBox.used = used;
        openBox.seen = System.currentTimeMillis();
        dirty = true;
    }

    private static void cleanup(MinecraftClient c) {
        String dim = dimOf(c);
        Iterator<Box> it = BOXES.iterator();
        while (it.hasNext()) {
            Box b = it.next();
            if (!b.dim.equals(dim) || b == openBox) {
                continue;
            }
            if (!c.world.getChunkManager().isChunkLoaded(b.x >> 4, b.z >> 4)) {
                continue;
            }
            if (!(c.world.getBlockEntity(new BlockPos(b.x, b.y, b.z)) instanceof Inventory)) {
                it.remove();
                dirty = true;
            }
        }
    }

    public static List<Hit> search(MinecraftClient c, String q) {
        List<Hit> out = new ArrayList<>();
        String s = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty() || c.player == null || c.world == null) {
            return out;
        }
        String dim = dimOf(c);
        for (Box b : BOXES) {
            int total = 0;
            int bestN = 0;
            String best = null;
            for (Map.Entry<String, Integer> e : b.items.entrySet()) {
                if (matches(e.getKey(), s)) {
                    total += e.getValue();
                    if (e.getValue() > bestN) {
                        bestN = e.getValue();
                        best = e.getKey();
                    }
                }
            }
            if (total == 0) {
                continue;
            }
            double d = b.dim.equals(dim)
                    ? Math.sqrt(c.player.squaredDistanceTo(b.x + 0.5, b.y + 0.5, b.z + 0.5))
                    : Double.MAX_VALUE;
            out.add(new Hit(b, total, best, d));
        }
        out.sort(Comparator.<Hit>comparingDouble(h -> h.dist).thenComparingInt(h -> -h.total));
        return out;
    }

    public static void refreshHits() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (query.isEmpty() || c.player == null || c.world == null) {
            HITS = new ArrayList<>();
            return;
        }
        HITS = search(c, query);
    }

    public static void setQuery(String q) {
        query = q == null ? "" : q.trim();
        VISITED.clear();
        refreshHits();
    }

    public static void clearQuery() {
        query = "";
        VISITED.clear();
        HITS = new ArrayList<>();
    }

    public static void toggleFit() {
        fitHint = !fitHint;
        dirty = true;
        save();
    }

    public static boolean matches(String id, String s) {
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return nameOf(id).contains(s) || path.contains(s);
    }

    private static String nameOf(String id) {
        return NAMES.computeIfAbsent(id, k -> new ItemStack(itemOf(k)).getName().getString().toLowerCase(Locale.ROOT));
    }

    public static Item itemOf(String id) {
        try {
            return Registries.ITEM.get(Identifier.of(id));
        } catch (Exception e) {
            return Registries.ITEM.get(Identifier.of("minecraft:barrier"));
        }
    }

    public static String blockName(Box b) {
        try {
            return Registries.BLOCK.get(Identifier.of(b.kind)).getName().getString();
        } catch (Exception e) {
            return "Контейнер";
        }
    }

    public static String dimOf(MinecraftClient c) {
        return c.world.getRegistryKey().getValue().toString();
    }

    public static String dimName(String dim) {
        switch (dim) {
            case "minecraft:overworld":
                return "Мир";
            case "minecraft:the_nether":
                return "Незер";
            case "minecraft:the_end":
                return "Энд";
            default:
                return dim.contains(":") ? dim.substring(dim.indexOf(':') + 1) : dim;
        }
    }

    public static String keyOf(Box b) {
        return b.dim + "|" + b.x + "|" + b.y + "|" + b.z;
    }

    public static String ageText(long ms) {
        long m = Math.max(0, (System.currentTimeMillis() - ms) / 60000);
        if (m < 1) {
            return "только что";
        }
        if (m < 60) {
            return m + " мин назад";
        }
        long h = m / 60;
        if (h < 24) {
            return h + " ч назад";
        }
        return (h / 24) + " дн назад";
    }

    private static String serverKey(MinecraftClient c) {
        ServerInfo e = c.getCurrentServerEntry();
        String raw = e != null ? e.address : "local";
        return raw.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static Path file(String key) {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_storage_" + key + ".json");
    }

    public static void save() {
        if (loadedKey == null) {
            return;
        }
        try {
            Data d = new Data();
            d.boxes = BOXES;
            d.fitHint = fitHint;
            Files.writeString(file(loadedKey), GSON.toJson(d), StandardCharsets.UTF_8);
            dirty = false;
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить склад", e);
        }
    }

    private static void load() {
        fitHint = true;
        Path f = file(loadedKey);
        if (!Files.exists(f)) {
            return;
        }
        try {
            Data d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
            if (d == null) {
                return;
            }
            fitHint = d.fitHint;
            if (d.boxes != null) {
                for (Box b : d.boxes) {
                    if (b != null && b.dim != null && b.items != null) {
                        BOXES.add(b);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить склад", e);
        }
    }
          }
