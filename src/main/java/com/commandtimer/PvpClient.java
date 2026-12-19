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
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class PvpClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("commandtimer");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Data {
        boolean spearOn = false;
        int minLunge = 1;
        int d1 = 1;
        int d2 = 3;
        boolean maceOn = false;
        int maceFall = 6;
        boolean pearlOn = true;
        int pearlCode = 0;
    }

    public static boolean spearOn = false;
    public static int minLunge = 1;
    public static int d1 = 1;
    public static int d2 = 3;
    public static boolean maceOn = false;
    public static int maceFall = 6;
    public static boolean pearlOn = true;
    public static int pearlCode = 0;

    private static KeyBinding pearlBind;
    private static boolean pearlWasDown;

    private static int lastSlot = -1;
    private static int spState;
    private static int spTimer;
    private static int spPrev;
    private static int spOriginSlot = -1;
    private static int spCooldown;

    private static int maceRestore;
    private static int macePrev;
    private static int maceCd;

    private static int pearlRestore;
    private static int pearlPrev;
    private static int pearlSwapSlot = -1;

    @Override
    public void onInitializeClient() {
        load();

        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("commandtimer", "pvp"));
        pearlBind = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.commandtimer.pearl", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, cat));

        ClientTickEvents.END_CLIENT_TICK.register(PvpClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> save());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("pvp").executes(ctx -> {
                    MinecraftClient mc = ctx.getSource().getClient();
                    mc.send(() -> mc.setScreen(new PvpScreen()));
                    return Command.SINGLE_SUCCESS;
                })));
    }

    // ---------- вспомогательное ----------

    private static boolean isSpear(ItemStack s) {
        return !s.isEmpty() && Registries.ITEM.getId(s.getItem()).getPath().endsWith("_spear");
    }

    private static int lunge(ItemStack s) {
        ItemEnchantmentsComponent comp = s.getEnchantments();
        for (RegistryEntry<Enchantment> e : comp.getEnchantments()) {
            String id = e.getKey().map(k -> k.getValue().toString()).orElse("");
            if (id.equals("minecraft:lunge")) {
                return comp.getLevel(e);
            }
        }
        return 0;
    }

    public static String keyName(int code) {
        if (code <= 0) {
            return "не задана";
        }
        String n = GLFW.glfwGetKeyName(code, 0);
        if (n != null && !n.isEmpty()) {
            return n.toUpperCase();
        }
        switch (code) {
            case GLFW.GLFW_KEY_SPACE:
                return "Пробел";
            case GLFW.GLFW_KEY_LEFT_SHIFT:
            case GLFW.GLFW_KEY_RIGHT_SHIFT:
                return "Shift";
            case GLFW.GLFW_KEY_LEFT_CONTROL:
            case GLFW.GLFW_KEY_RIGHT_CONTROL:
                return "Ctrl";
            case GLFW.GLFW_KEY_LEFT_ALT:
            case GLFW.GLFW_KEY_RIGHT_ALT:
                return "Alt";
            case GLFW.GLFW_KEY_TAB:
                return "Tab";
            default:
                return "код " + code;
        }
    }

    private static void msg(MinecraftClient c, String text) {
        if (c.player != null) {
            c.player.sendMessage(Text.literal(text), true);
        }
    }

    private static int resolveReturnSlot(PlayerInventory inv, int candidate, int fallback) {
        if (candidate >= 0 && candidate < 9 && !isSpear(inv.getStack(candidate))) {
            return candidate;
        }
        if (fallback >= 0 && fallback < 9 && !isSpear(inv.getStack(fallback))) {
            return fallback;
        }
        for (int i = 0; i < 9; i++) {
            if (!isSpear(inv.getStack(i))) {
                return i;
            }
        }
        return candidate >= 0 ? candidate : 0;
    }

    // ---------- главный тик ----------

    private static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null || c.interactionManager == null) {
            lastSlot = -1;
            spState = 0;
            spOriginSlot = -1;
            maceRestore = 0;
            pearlRestore = 0;
            pearlSwapSlot = -1;
            return;
        }
        PlayerInventory inv = c.player.getInventory();
        int sel = inv.getSelectedSlot();

        // возврат слота после жемчуга
        if (pearlRestore > 0 && --pearlRestore == 0) {
            if (pearlSwapSlot >= 0) {
                c.interactionManager.clickSlot(c.player.playerScreenHandler.syncId, pearlSwapSlot, pearlPrev,
                        SlotActionType.SWAP, c.player);
                pearlSwapSlot = -1;
            }
            inv.setSelectedSlot(pearlPrev);
        }

        // клавиша жемчуга: своя (из меню) и обычная из настроек управления
        boolean trigger = false;
        while (pearlBind.wasPressed()) {
            trigger = true;
        }
        if (pearlCode > 0) {
            boolean down = GLFW.glfwGetKey(c.getWindow().getHandle(), pearlCode) == GLFW.GLFW_PRESS;
            if (down && !pearlWasDown) {
                trigger = true;
            }
            pearlWasDown = down;
        }
        if (trigger && pearlOn && c.currentScreen == null) {
            throwPearl(c);
        }

        boolean combat = !c.player.isCreative() && !c.player.isSpectator() && c.currentScreen == null;
        boolean busy = maceRestore > 0 || pearlRestore > 0;

        // булава
        if (maceRestore > 0 && --maceRestore == 0) {
            inv.setSelectedSlot(macePrev);
        }
        if (maceCd > 0) {
            maceCd--;
        }
        if (combat && maceOn && maceRestore == 0 && maceCd <= 0 && !busy
                && !c.player.isOnGround() && c.player.fallDistance >= maceFall
                && c.crosshairTarget instanceof EntityHitResult eh
                && eh.getEntity() instanceof LivingEntity target
                && target != c.player && target.isAlive()) {
            int mi = -1;
            for (int i = 0; i < 9; i++) {
                if (inv.getStack(i).isOf(Items.MACE)) {
                    mi = i;
                    break;
                }
            }
            if (mi >= 0) {
                macePrev = inv.getSelectedSlot();
                inv.setSelectedSlot(mi);
                c.interactionManager.attackEntity(c.player, target);
                c.player.swingHand(Hand.MAIN_HAND);
                maceRestore = 4;
                maceCd = 12;
            }
        }

        // копьё
        if (!spearOn || !combat) {
            if (spState != 0 && spOriginSlot >= 0) {
                inv.setSelectedSlot(resolveReturnSlot(inv, spOriginSlot, spPrev));
            }
            spState = 0;
            spOriginSlot = -1;
            lastSlot = inv.getSelectedSlot();
            return;
        }
        sel = inv.getSelectedSlot();
        if (busy || maceRestore > 0) {
            lastSlot = sel;
            return;
        }
        if (spState == 0) {
            if (spCooldown > 0) {
                spCooldown--;
            } else if (lastSlot >= 0 && sel != lastSlot) {
                ItemStack st = inv.getStack(sel);
                if (isSpear(st) && lunge(st) >= minLunge) {
                    spOriginSlot = !isSpear(inv.getStack(lastSlot)) ? lastSlot : resolveReturnSlot(inv, spOriginSlot, lastSlot);
                    spPrev = spOriginSlot;
                    spState = 1;
                    spTimer = Math.max(1, d1);
                }
            }
            if (spState == 0) {
                lastSlot = sel;
            }
        } else if (spState == 1) {
            if (--spTimer <= 0) {
                KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(c.options.attackKey));
                spState = 2;
                spTimer = Math.max(1, d2);
            }
        } else {
            if (--spTimer <= 0) {
                int returnSlot = resolveReturnSlot(inv, spOriginSlot, spPrev);
                inv.setSelectedSlot(returnSlot);
                spState = 0;
                spOriginSlot = -1;
                spCooldown = 6;
                lastSlot = returnSlot;
            }
        }
    }

    private static void throwPearl(MinecraftClient c) {
        if (pearlRestore > 0) {
            return;
        }
        PlayerInventory inv = c.player.getInventory();
        int slot = -1;
        for (int i = 0; i < 36; i++) {
            if (inv.getStack(i).isOf(Items.ENDER_PEARL)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            msg(c, "Нет эндер-жемчуга");
            return;
        }
        if (c.player.getItemCooldownManager().isCoolingDown(inv.getStack(slot))) {
            msg(c, "Жемчуг на перезарядке");
            return;
        }
        int sel = inv.getSelectedSlot();
        pearlPrev = sel;
        pearlSwapSlot = -1;
        if (slot >= 9) {
            c.interactionManager.clickSlot(c.player.playerScreenHandler.syncId, slot, sel,
                    SlotActionType.SWAP, c.player);
            pearlSwapSlot = slot;
        } else {
            inv.setSelectedSlot(slot);
        }
        c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
        c.player.swingHand(Hand.MAIN_HAND);
        pearlRestore = 3;
    }

    // ---------- сохранение ----------

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("commandtimer_pvp.json");
    }

    public static void save() {
        try {
            Data d = new Data();
            d.spearOn = spearOn;
            d.minLunge = minLunge;
            d.d1 = d1;
            d.d2 = d2;
            d.maceOn = maceOn;
            d.maceFall = maceFall;
            d.pearlOn = pearlOn;
            d.pearlCode = pearlCode;
            Files.writeString(file(), GSON.toJson(d), StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("Не удалось сохранить настройки ПвП", e);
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
            spearOn = d.spearOn;
            minLunge = d.minLunge;
            d1 = Math.max(1, d.d1);
            d2 = Math.max(2, d2);
            maceOn = d.maceOn;
            maceFall = d.maceFall;
            pearlOn = d.pearlOn;
            pearlCode = d.pearlCode;
        } catch (Exception e) {
            LOGGER.warn("Не удалось загрузить настройки ПвП", e);
        }
    }
}
