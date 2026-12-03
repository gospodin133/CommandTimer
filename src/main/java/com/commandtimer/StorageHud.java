package com.commandtimer;

import com.commandtimer.StorageClient.Hit;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class StorageHud {
    private static final int MAX_MARKERS = 5;
    private static final int MARGIN = 22;
    private static final int PURPLE = 0xFFA77BFF;
    private static final int PINK = 0xFFFF7EC8;

    private StorageHud() {
    }

    private static final class Cam {
        final double ex, ey, ez, fx, fy, fz, rx, rz, ux, uy, uz, th, aspect;
        final int w, h;

        Cam(MinecraftClient c, int w, int h) {
            Vec3d eye = c.player.getEyePos();
            ex = eye.x;
            ey = eye.y;
            ez = eye.z;
            double yaw = Math.toRadians(c.player.getYaw());
            double pitch = Math.toRadians(c.player.getPitch());
            fx = -Math.sin(yaw) * Math.cos(pitch);
            fy = -Math.sin(pitch);
            fz = Math.cos(yaw) * Math.cos(pitch);
            rx = -Math.cos(yaw);
            rz = -Math.sin(yaw);
            ux = -rz * fy;
            uy = rz * fx - rx * fz;
            uz = rx * fy;
            th = Math.tan(Math.toRadians(c.options.getFov().getValue()) / 2.0);
            aspect = (double) w / h;
            this.w = w;
            this.h = h;
        }

        double[] project(double x, double y, double z) {
            double dx = x - ex;
            double dy = y - ey;
            double dz = z - ez;
            double cx = dx * rx + dz * rz;
            double cy = dx * ux + dy * uy + dz * uz;
            double cz = dx * fx + dy * fy + dz * fz;
            double sx = 0;
            double sy = 0;
            if (cz > 0.05) {
                sx = w / 2.0 + (cx / (cz * th * aspect)) * (w / 2.0);
                sy = h / 2.0 - (cy / (cz * th)) * (h / 2.0);
            }
            return new double[]{sx, sy, cz, cx, cy};
        }
    }

    public static void render(DrawContext ctx) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || c.options.hudHidden) {
            return;
        }
        String q = StorageClient.query;
        if (q.isEmpty()) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        TextRenderer font = c.textRenderer;
        ctx.drawCenteredTextWithShadow(font, Text.literal("Поиск: " + q + "  (/find - сброс)"), w / 2, 4, 0xFFC9A8FF);

        String dim = StorageClient.dimOf(c);
        Cam cam = new Cam(c, w, h);
        List<Hit> list = StorageClient.HITS;
        int shown = 0;
        for (Hit hit : list) {
            if (shown >= MAX_MARKERS) {
                break;
            }
            if (!hit.box.dim.equals(dim) || StorageClient.VISITED.contains(StorageClient.keyOf(hit.box))) {
                continue;
            }
            drawOne(ctx, c, cam, hit);
            shown++;
        }
    }

    private static void drawOne(DrawContext ctx, MinecraftClient c, Cam cam, Hit hit) {
        double bx = hit.box.x;
        double by = hit.box.y;
        double bz = hit.box.z;
        double dist = Math.sqrt(c.player.squaredDistanceTo(bx + 0.5, by + 0.5, bz + 0.5));

        double[] top = cam.project(bx + 0.5, by + 1.7, bz + 0.5);
        double sx = top[0];
        double sy = top[1];
        boolean inFront = top[2] > 0.05;
        boolean on = inFront && sx > MARGIN && sx < cam.w - MARGIN && sy > MARGIN && sy < cam.h - MARGIN;

        if (on) {
            drawFrame(ctx, cam, bx, by, bz);
        } else {
            double dirx;
            double diry;
            if (inFront) {
                dirx = sx - cam.w / 2.0;
                diry = sy - cam.h / 2.0;
            } else {
                dirx = top[3];
                diry = -top[4];
            }
            double len = Math.hypot(dirx, diry);
            if (len < 1e-6) {
                dirx = 0;
                diry = 1;
                len = 1;
            }
            dirx /= len;
            diry /= len;
            double tx = Math.abs(dirx) < 1e-6 ? Double.MAX_VALUE : (cam.w / 2.0 - MARGIN) / Math.abs(dirx);
            double ty = Math.abs(diry) < 1e-6 ? Double.MAX_VALUE : (cam.h / 2.0 - MARGIN) / Math.abs(diry);
            double t = Math.min(tx, ty);
            sx = cam.w / 2.0 + dirx * t;
            sy = cam.h / 2.0 + diry * t;
        }

        int ix = (int) sx;
        int iy = (int) sy;
        ctx.fill(ix - 13, iy - 13, ix + 13, iy + 13, 0xD0160B2A);
        outline(ctx, ix - 13, iy - 13, ix + 13, iy + 13, on ? PINK : PURPLE);
        ctx.drawItem(new ItemStack(StorageClient.itemOf(hit.icon)), ix - 8, iy - 8);
        ctx.drawCenteredTextWithShadow(c.textRenderer, Text.literal((int) dist + " м"), ix, iy + 16, 0xFFFFFFFF);
    }

    private static void drawFrame(DrawContext ctx, Cam cam, double bx, double by, double bz) {
        double minX = 1e9;
        double minY = 1e9;
        double maxX = -1e9;
        double maxY = -1e9;
        for (int i = 0; i < 8; i++) {
            double[] p = cam.project(bx + (i & 1), by + ((i >> 1) & 1), bz + ((i >> 2) & 1));
            if (p[2] <= 0.05) {
                return;
            }
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minY = Math.min(minY, p[1]);
            maxY = Math.max(maxY, p[1]);
        }
        int x1 = (int) minX - 2;
        int y1 = (int) minY - 2;
        int x2 = (int) maxX + 2;
        int y2 = (int) maxY + 2;
        if (x2 - x1 < 12) {
            int mid = (x1 + x2) / 2;
            x1 = mid - 6;
            x2 = mid + 6;
        }
        if (y2 - y1 < 12) {
            int mid = (y1 + y2) / 2;
            y1 = mid - 6;
            y2 = mid + 6;
        }
        ctx.fill(x1, y1, x2, y2, 0x22FF7EC8);
        outline(ctx, x1, y1, x2, y2, PINK);
        outline(ctx, x1 + 1, y1 + 1, x2 - 1, y2 - 1, PINK);
    }

    public static void renderSlots(DrawContext ctx, MinecraftClient c, GenericContainerScreen gs) {
        String q = StorageClient.query.trim().toLowerCase(Locale.ROOT);
        boolean fit = StorageClient.fitHint;
        if (q.isEmpty() && !fit) {
            return;
        }
        GenericContainerScreenHandler h = gs.getScreenHandler();
        int rows = h.getRows();
        int n = rows * 9;
        int ox = (gs.width - 176) / 2;
        int oy = (gs.height - (114 + rows * 18)) / 2;

        Set<String> inChest = new HashSet<>();
        for (int i = 0; i < n; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (!st.isEmpty()) {
                inChest.add(Registries.ITEM.getId(st.getItem()).toString());
            }
        }

        for (int i = 0; i < h.slots.size(); i++) {
            Slot slot = h.getSlot(i);
            ItemStack st = slot.getStack();
            if (st.isEmpty()) {
                continue;
            }
            String id = Registries.ITEM.getId(st.getItem()).toString();
            boolean bySearch = !q.isEmpty() && StorageClient.matches(id, q);
            boolean byFit = fit && i >= n && inChest.contains(id);
            if (!bySearch && !byFit) {
                continue;
            }
            int x = ox + slot.x;
            int y = oy + slot.y;
            ctx.fill(x, y, x + 16, y + 16, bySearch ? 0x55FFD24A : 0x5566FF99);
            outline(ctx, x - 1, y - 1, x + 17, y + 17, bySearch ? 0xFFFFD24A : 0xFF66FF99);
        }

        if (!q.isEmpty()) {
            ctx.drawTextWithShadow(c.textRenderer, "Подсветка: " + StorageClient.query, 6, 6, 0xFFFFD24A);
        }
    }

    private static void outline(DrawContext c, int x1, int y1, int x2, int y2, int col) {
        c.fill(x1, y1, x2, y1 + 1, col);
        c.fill(x1, y2 - 1, x2, y2, col);
        c.fill(x1, y1, x1 + 1, y2, col);
        c.fill(x2 - 1, y1, x2, y2, col);
    }
          }
