package com.commandtimer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;

import java.util.ArrayList;
import java.util.List;

public final class GuardHud {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private GuardHud() {
    }

    public static void render(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || c.options.hudHidden) {
            return;
        }
        if (GuardClient.panel) {
            drawPanel(ctx, c);
        }
        if (GuardClient.light) {
            drawLight(ctx, c);
        }
        drawAlert(ctx, c);
    }

    private static void drawPanel(DrawContext ctx, MinecraftClient c) {
        List<ItemStack> rows = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack st = c.player.getEquippedStack(slot);
            if (!st.isEmpty() && st.isDamageable() && st.getMaxDamage() > 0) {
                rows.add(st);
            }
        }
        if (rows.isEmpty()) {
            return;
        }
        TextRenderer font = c.textRenderer;
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        int pw = 96;
        int rowH = 20;
        int x = w - pw - 4;
        int y = h / 2 - rows.size() * rowH / 2;

        for (ItemStack st : rows) {
            int max = st.getMaxDamage();
            int left = max - st.getDamage();
            float ratio = Math.max(0f, Math.min(1f, left / (float) max));
            int color = left * 100 <= GuardClient.pct * max ? 0xFFFF5555 : (ratio < 0.5f ? 0xFFFFC857 : 0xFF66FF99);

            ctx.fill(x, y, x + pw, y + rowH - 2, 0xB0160B2A);
            ctx.drawItem(st, x + 2, y + 1);
            ctx.drawTextWithShadow(font, String.valueOf(left), x + 22, y + 1, color);
            int bx = x + 22;
            int bw = pw - 26;
            ctx.fill(bx, y + 11, bx + bw, y + 14, 0xFF2A1F45);
            ctx.fill(bx, y + 11, bx + (int) (bw * ratio), y + 14, color);
            y += rowH;
        }
    }

    private static void drawLight(DrawContext ctx, MinecraftClient c) {
        ClientWorld world = c.world;
        BlockPos pos;
        if (c.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            pos = hit.getBlockPos().offset(hit.getSide());
        } else {
            pos = c.player.getBlockPos();
        }

        int block = world.getLightLevel(LightType.BLOCK, pos);
        int sky = world.getLightLevel(LightType.SKY, pos);
        String dim = world.getRegistryKey().getValue().toString();

        boolean spawn;
        String detail;
        if ("minecraft:the_nether".equals(dim)) {
            spawn = block <= 7;
            detail = " (свет " + block + ")";
        } else if ("minecraft:the_end".equals(dim)) {
            spawn = block == 0;
            detail = " (свет " + block + ")";
        } else {
            int eff = sky - world.getAmbientDarkness();
            spawn = block == 0 && eff <= 7;
            detail = " (блоки " + block + ", небо " + sky + ")";
        }

        String text = (spawn ? "Мобы МОГУТ спавниться" : "Мобы не спавнятся") + detail;
        TextRenderer font = c.textRenderer;
        int w = ctx.getScaledWindowWidth();
        int tw = font.getWidth(text);
        int y = 16;
        ctx.fill(w / 2 - tw / 2 - 5, y - 2, w / 2 + tw / 2 + 5, y + 10, 0xA0160B2A);
        ctx.drawCenteredTextWithShadow(font, Text.literal(text), w / 2, y, spawn ? 0xFFFF5555 : 0xFF66FF99);
    }

    private static void drawAlert(DrawContext ctx, MinecraftClient c) {
        if (GuardClient.alertText == null) {
            return;
        }
        long age = System.currentTimeMillis() - GuardClient.alertStart;
        if (age > 4000) {
            GuardClient.alertText = null;
            return;
        }
        float f = age < 200 ? age / 200f : (age > 3400 ? 1f - (age - 3400) / 600f : 1f);
        int a = (int) (255 * Math.max(0f, Math.min(1f, f)));
        if (a < 8) {
            return;
        }
        TextRenderer font = c.textRenderer;
        int w = ctx.getScaledWindowWidth();
        int tw = font.getWidth(GuardClient.alertText);
        int y = 32;
        ctx.fill(w / 2 - tw / 2 - 6, y - 3, w / 2 + tw / 2 + 6, y + 11, ((a * 3 / 4) << 24) | 0x160B2A);
        ctx.drawCenteredTextWithShadow(font, Text.literal(GuardClient.alertText), w / 2, y,
                (a << 24) | (GuardClient.alertColor & 0xFFFFFF));
    }
    }
