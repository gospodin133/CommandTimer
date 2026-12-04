package com.commandtimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.SelectMerchantTradeC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class AutoTradeClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int[] PERIODS = {2, 3, 5};

    public static class Deal {
        public String give;
        public String get;
        public boolean on = true;

        public Deal(String give, String get) {
            this.give = give;
            this.get = get;
        }
    }

    private static class Data {
        boolean enabled = true;
        boolean closeAfter = true;
        int speed = 1;
        List<Deal> deals = new ArrayList<>();
    }

    public static final List<Deal> DEALS = new ArrayList<>();
    public static boolean enabled = true;
    public static boolean closeAfter = true;
    public static int speed = 1;

    private static Screen lastScreen;
    private static int phase;
    private static int idx;
    private static int step;
    private static int timer;
    private static int waited;
    private static int fails;
    private static int done;
    private static String status = "";

    private static List<Item> allItems;

    @Override
    public void onInitializeClient() {
        load();
        ClientTickEvents.END_CLIENT_TICK.register(AutoTradeClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof MerchantScreen) {
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                    if (enabled && !status.isEmpty()) {
                        ctx.drawCenteredTextWithShadow(client.textRenderer, Text.literal(status), s.width / 2, 4, 0xFFC9A8FF);
                    }
                });
            }
        });
    }

    private static void tick(MinecraftClient c) {
        Screen s = c.currentScreen;
        if (!(s instanceof MerchantScreen ms) || c.player == null
                || c.getNetworkHandler() == null || c.interactionManager == null) {
            lastScreen = null;
            return;
        }
        if (s != lastScreen) {
            lastScreen = s;
            phase = 0;
            idx = -1;
            step = 0;
            timer = 0;
            waited = 0;
            fails = 0;
            done = 0;
            status = enabled ? "Авто-торговля: ищу сделку..." : "";
        }
        if (!enabled) {
            status = "";
            return;
        }
        if (DEALS.isEmpty()) {
            status = "Авто-торговля: сделки не заданы (K - Авто-торговля)";
            return;
        }

        MerchantScreenHandler h = ms.getScreenHandler();
        TradeOfferList offers = h.getRecipes();

        if (phase == 0) {
            if (offers.isEmpty()) {
                if (++waited > 80) {
                    phase = 2;
                    status = "Авто-торговля: у жителя нет предложений";
                }
                return;
            }
            idx = findMatch(offers);
            if (idx < 0) {
                phase = 2;
                status = "Авто-торговля: нужной сделки у этого жителя нет";
                return;
            }
            phase = 1;
            step = 0;
            timer = 0;
        }
        if (phase != 1) {
            return;
        }

        if (++timer < PERIODS[Math.max(0, Math.min(2, speed))]) {
            return;
        }
        timer = 0;

        if (idx >= offers.size()) {
            finish(c, "список предложений изменился");
            return;
        }
        TradeOffer o = offers.get(idx);
        if (o.isDisabled()) {
            finish(c, "у жителя закончился запас");
            return;
        }

        if (step == 0) {
            h.setRecipeIndex(idx);
            h.switchTo(idx);
            c.getNetworkHandler().sendPacket(new SelectMerchantTradeC2SPacket(idx));
            step = 1;
            return;
        }

        ItemStack out = h.getSlot(2).getStack();
        if (!out.isEmpty() && out.getItem() == o.getSellItem().getItem()) {
            c.interactionManager.clickSlot(h.syncId, 2, 0, SlotActionType.QUICK_MOVE, c.player);
            done++;
            fails = 0;
            status = "Авто-торговля: обменов " + done + "  (Esc - стоп)";
            if (done >= 5000) {
                finish(c, "достигнут предел за один раз");
                return;
            }
        } else if (++fails >= 4) {
            finish(c, "не хватает предметов или нет места в инвентаре");
            return;
        }
        step = 0;
    }

    private static int findMatch(TradeOfferList offers) {
        for (int i = 0; i < offers.size(); i++) {
            TradeOffer o = offers.get(i);
            String buy = idOf(o.getDisplayedFirstBuyItem().getItem());
            String sell = idOf(o.getSellItem().getItem());
            for (Deal d : DEALS) {
                if (d.on && d.give.equals(buy) && d.get.equals(sell)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static void finish(MinecraftClient c, String why) {
        phase = 2;
        status = "Авто-торговля: готово, обменов " + done + " (" + why + ")";
        if (c.player != null) {
            c.player.sendMessage(Text.literal("Авто-торговля: обменов " + done + ", причина остановки: " + why), false);
            if (closeAfter) {
                c.player.closeHandledScreen();
            }
        }
    }

    public static boolean addDeal(Item give, Item get) {
        String g = idOf(give);
        String r = idOf(get);
        for (Deal d : DEALS) {
            if (d.give.equals(g) && d.get.equals(r)) {
                return false;
            }
        }
        DEALS.add(new Deal(g, r));
        save();
        return true;
    }

    public static String idOf(Item item) {
        return Registries.ITEM.getId(item).toString();
    }

    public static Item itemOf(String id) {
        try {
            return Registries.ITEM.get(Identifier.of(id));
        } catch (Exception e) {
            return Items.BARRIER;
        }
    }

    public static String nameOf(Item item) {
        return new ItemStack(item).getName().getString();
    }

    public static List<Item> search(String query) {
        List<Item> exact = new ArrayList<>();
        List<Item> rest = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return exact;
        }
        String stem = q.length() > 4 ? q.substring(0, q.length() - 1) : q;
        if (allItems == null) {
            allItems = new ArrayList<>();
            for (Item it : Registries.ITEM) {
                if (it != Items.AIR) {
                    allItems.add(it);
                }
            }
        }
        for (Item it : allItems) {
            String name = nameOf(it).toLowerCase(Locale.ROOT);
            String path = Registries.ITEM.getId(it).getPath();
            if (name.contains(q) || path.contains(q)) {
                exact.add(it);
            } else if (name.contains(stem)) {
                rest.add(it);
            }
        }
        Comparator<Item> byLen = Comparator.comparingInt(it -> nameOf(it).length());
        exact.sort(byLen);
        rest.sort(byLen);
        exact.addAll(rest);
        return exact;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_autotrade.json");
    }

    public static void save() {
        try {
            Data d = new Data();
            d.enabled = enabled;
            d.closeAfter = closeAfter;
            d.speed = speed;
            d.deals = DEALS;
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить авто-торговлю", e);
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
            enabled = d.enabled;
            closeAfter = d.closeAfter;
            speed = d.speed;
            if (d.deals != null) {
                for (Deal x : d.deals) {
                    if (x != null && x.give != null && x.get != null) {
                        DEALS.add(x);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить авто-торговлю", e);
        }
    }
                                                  }
