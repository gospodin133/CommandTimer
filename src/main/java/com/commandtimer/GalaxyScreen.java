package com.commandtimer;

import com.commandtimer.MissionClient.Done;
import com.commandtimer.MissionClient.Mission;
import com.commandtimer.MusicClient.Track;
import com.commandtimer.StorageClient.Box;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GalaxyScreen extends Screen {
    private static final class Body {
        int kind;
        float r;
        float base;
        float size = 2f;
        int color = 0xFFFFFF;
        float phase;
        float prog;
        String title = "";
        String sub = "";
        String trackId;
        ItemStack icon;
        float sx;
        float sy;
        float dp = 1f;
    }

    private final List<Body> bodies = new ArrayList<>();
    private final float[][] dust = new float[300][4];
    private final float[][] neb = new float[7][5];
    private final long t0 = System.currentTimeMillis();
    private long last = t0;
    private long nextShoot = t0 + 3000;
    private float pulse;
    private float shootT = -1f;
    private float shootX;
    private float shootY;
    private ButtonWidget closeBtn;

    public GalaxyScreen() {
        super(Text.literal("Созвездие"));
        build();
    }

    // ---------- генерация ----------

    private static float u(int seed, int k) {
        long z = seed * 0x9E3779B97F4A7C15L + k * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return ((z >>> 40) & 0xFFFFFF) / (float) 0x1000000;
    }

    private static int hsv(float h, float s, float v) {
        h = h - (float) Math.floor(h);
        float r;
        float g;
        float b;
        int i = (int) (h * 6f);
        float f = h * 6f - i;
        float p = v * (1f - s);
        float q = v * (1f - f * s);
        float t = v * (1f - (1f - f) * s);
        switch (i % 6) {
            case 0:
                r = v;
                g = t;
                b = p;
                break;
            case 1:
                r = q;
                g = v;
                b = p;
                break;
            case 2:
                r = p;
                g = v;
                b = t;
                break;
            case 3:
                r = p;
                g = q;
                b = v;
                break;
            case 4:
                r = t;
                g = p;
                b = v;
                break;
            default:
                r = v;
                g = p;
                b = q;
                break;
        }
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static void place(Body b, int seed) {
        int arm = (seed & 0x7fffffff) % 3;
        float ur = u(seed, 1);
        b.r = 36f + 210f * (float) Math.pow(ur, 0.75);
        b.base = arm * 2.0944f + b.r * 0.017f + (u(seed, 2) - 0.5f) * 0.5f;
        b.phase = u(seed, 3) * 6.28f;
    }

    private Body body(int kind, int seed) {
        Body b = new Body();
        b.kind = kind;
        place(b, seed);
        bodies.add(b);
        return b;
    }

    private void build() {
        int n = 0;
        for (Done d : MissionClient.DONE) {
            if (n++ >= 80) {
                break;
            }
            int seed = d.blockId.hashCode() * 31 + n;
            Body b = body(0, seed);
            b.size = 2.2f + (float) Math.min(2.8, Math.log10(Math.max(10, d.target)) * 1.1);
            b.color = hsv(0.5f + 0.5f * u(seed, 4), 0.28f, 1f);
            b.title = MissionClient.blockOf(d.blockId).getName().getString() + " x" + d.target;
            b.sub = "за " + MissionClient.formatDuration(d.ticks);
            b.icon = MissionClient.iconOf(d.blockId);
        }

        n = 0;
        for (Mission m : MissionClient.ACTIVE) {
            if (n++ >= 20) {
                break;
            }
            int seed = m.blockId.hashCode() * 17 + n;
            Body b = body(1, seed);
            b.size = 2.6f;
            b.color = 0xFF7EC8;
            b.prog = Math.min(1f, m.progress / (float) Math.max(1, m.target));
            b.title = MissionClient.blockOf(m.blockId).getName().getString();
            b.sub = m.progress + " / " + m.target;
            b.icon = MissionClient.iconOf(m.blockId);
        }

        n = 0;
        for (Track t : MusicClient.TRACKS) {
            if (n >= 40) {
                break;
            }
            int seed = t.id.hashCode();
            Body b = new Body();
            b.kind = 2;
            b.r = 95f + (n % 5) * 32f;
            b.base = u(seed, 2) * 6.28f;
            b.phase = u(seed, 3) * 6.28f;
            b.size = 3f + u(seed, 5) * 2.5f;
            b.color = hsv(0.45f + 0.55f * u(seed, 4), 0.5f, 1f);
            b.title = t.title;
            b.sub = "трек";
            b.trackId = t.id;
            bodies.add(b);
            n++;
        }

        n = 0;
        for (Box x : StorageClient.BOXES) {
            if (n++ >= 60) {
                break;
            }
            int seed = x.x * 73856093 ^ x.y * 19349663 ^ x.z * 83492791;
            Body b = body(3, seed);
            b.size = 1.2f;
            b.color = 0xFFD27A;
            b.title = "Контейнер " + x.x + " " + x.y + " " + x.z;
            int total = 0;
            for (int v : x.items.values()) {
                total += v;
            }
            b.sub = "предметов: " + total;
        }

        for (int i = 0; i < 70; i++) {
            int seed = 9000 + i;
            Body b = body(4, seed);
            b.size = 1f + u(seed, 5) * 1.2f;
            b.color = hsv(0.5f + 0.5f * u(seed, 4), 0.3f, 1f);
        }

        Random rnd = new Random(7);
        for (float[] s : dust) {
            s[0] = rnd.nextFloat();
            s[1] = rnd.nextFloat();
            s[2] = 0.3f + rnd.nextFloat() * 0.7f;
            s[3] = rnd.nextFloat() * 6.28f;
        }
        for (float[] q : neb) {
            q[0] = rnd.nextFloat() * 6.28f;
            q[1] = 30f + rnd.nextFloat() * 170f;
            q[2] = 70f + rnd.nextFloat() * 70f;
            q[3] = 0.62f + 0.35f * rnd.nextFloat();
            q[4] = rnd.nextFloat() * 6.28f;
        }
    }

    // ---------- экран ----------

    @Override
    protected void init() {
        closeBtn = ButtonWidget.builder(Text.literal(""), btn -> this.close())
                .dimensions(this.width - 60, 8, 52, 16).build();
        closeBtn.setAlpha(0f);
        this.addDrawableChild(closeBtn);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int h = this.height;
        for (int i = 0; i < h; i += 3) {
            ctx.fill(0, i, this.width, i + 3, MusicHud.lerp(0xFF05030F, 0xFF150B33, i / (float) h));
        }
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        TextRenderer font = this.textRenderer;
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        double t = (now - t0) / 1000.0;
        int w = this.width;
        int h = this.height;
        float cx = w / 2f;
        float cy = h / 2f + 6f;
        float scale = Math.min(w / 560f, h / 300f);
        float px = (mx - cx) * 0.04f;
        float py = (my - cy) * 0.04f;

        Track cur = MusicClient.current;
        boolean playing = MusicClient.playing && cur != null;
        float bass = 0f;
        if (playing) {
            float[] lev = MusicViz.levels(cur, MusicClient.elapsed * 50);
            bass = Math.max(lev[0], lev[1]);
        }
        pulse += (bass - pulse) * (bass > pulse ? 0.5f : 0.1f);

        // туманности
        for (float[] q : neb) {
            float ang = q[0] + (float) t * 0.015f;
            int nx = (int) (cx + Math.cos(ang) * q[1] * scale + px * 0.5f);
            int ny = (int) (cy + Math.sin(ang) * q[1] * scale * 0.58f + py * 0.5f);
            int rgb = hsv(q[3], 0.7f, 1f);
            float rad = q[2] * scale * (1f + 0.08f * (float) Math.sin(t * 0.6 + q[4]));
            for (int k = 0; k < 7; k++) {
                int r = (int) (rad * (1f - k / 7f));
                ctx.fill(nx - r, ny - r, nx + r, ny + r, (5 << 24) | rgb);
            }
        }

        // звёздная пыль
        for (float[] s : dust) {
            float tw = 0.4f + 0.6f * (float) (0.5 + 0.5 * Math.sin(t * (1.0 + s[2]) + s[3]));
            int a = (int) (255 * tw * s[2]);
            int x = (int) (s[0] * w + px * s[2] * 2f);
            int y = (int) (s[1] * h + py * s[2] * 2f);
            int sz = s[2] > 0.9f ? 2 : 1;
            ctx.fill(x, y, x + sz, y + sz, (a << 24) | 0xFFFFFF);
        }

        // ядро
        int coreR = (int) (5 + pulse * 10 + 1.5 * Math.sin(t * 1.2));
        for (int k = 6; k >= 1; k--) {
            int r = (int) (coreR * (0.6f + k * 0.9f));
            int a = 8 + (7 - k) * 7;
            int rgb = MusicHud.lerp(0xFFA77BFF, 0xFFFF7EC8, k / 6f) & 0xFFFFFF;
            ctx.fill((int) cx - r, (int) cy - r, (int) cx + r, (int) cy + r, (a << 24) | rgb);
        }
        ctx.fill((int) cx - 2, (int) cy - 2, (int) cx + 3, (int) cy + 3, 0xFFFFFFFF);
        int arm = 6 + (int) (pulse * 16);
        ctx.fill((int) cx - arm, (int) cy, (int) cx + arm + 1, (int) cy + 1, 0xAAFFFFFF);
        ctx.fill((int) cx, (int) cy - arm, (int) cx + 1, (int) cy + arm + 1, 0xAAFFFFFF);

        // позиции тел
        for (Body b : bodies) {
            float omega = 0.22f / (1f + b.r * 0.02f);
            float ang = b.base + (float) t * omega;
            float x = (float) Math.cos(ang) * b.r;
            float y = (float) Math.sin(ang) * b.r * 0.58f;
            b.dp = 0.85f + 0.3f * (float) Math.sin(ang);
            b.sx = cx + x * scale + px * (b.r / 200f);
            b.sy = cy + y * scale + py * (b.r / 200f);
        }

        // созвездие
        Body prev = null;
        int lines = 0;
        for (Body b : bodies) {
            if (b.kind != 0) {
                continue;
            }
            if (prev != null && lines++ < 24) {
                line(ctx, prev.sx, prev.sy, b.sx, b.sy, 0x44B388FF);
            }
            prev = b;
        }

        // тела
        Body hover = null;
        float best = 100f;
        for (Body b : bodies) {
            int x = Math.round(b.sx);
            int y = Math.round(b.sy);
            float tw = 0.6f + 0.4f * (float) Math.sin(t * 2.0 + b.phase);

            if (b.kind == 0) {
                int core = Math.max(1, Math.round(b.size * 0.6f * scale * 1.6f * b.dp));
                int hr = core + 3;
                ctx.fill(x - hr, y - hr, x + hr + 1, y + hr + 1, (22 << 24) | b.color);
                ctx.fill(x - core - 1, y - core - 1, x + core + 2, y + core + 2, (60 << 24) | b.color);
                ctx.fill(x - core, y - core, x + core + 1, y + core + 1, 0xFF000000 | b.color);
                int ar = (int) (core * (2f + 2f * tw));
                int aa = (int) (150 * tw);
                ctx.fill(x - ar, y, x + ar + 1, y + 1, (aa << 24) | 0xFFFFFF);
                ctx.fill(x, y - ar, x + 1, y + ar + 1, (aa << 24) | 0xFFFFFF);
            } else if (b.kind == 1) {
                int rr = Math.max(3, Math.round(b.size * scale * 1.2f)) + 2;
                int a = (int) (70 + 150 * b.prog * (0.6f + 0.4f * (float) Math.sin(t * 3 + b.phase)));
                outline(ctx, x - rr, y - rr, x + rr + 1, y + rr + 1, (a << 24) | 0xFF7EC8);
                int c = 1 + (int) (b.prog * 2);
                ctx.fill(x - c, y - c, x + c + 1, y + c + 1, 0xFFFF7EC8);
            } else if (b.kind == 2) {
                int rr = Math.max(2, Math.round(b.size * scale * 1.4f * b.dp));
                boolean isCur = playing && b.trackId != null && b.trackId.equals(cur.id);
                if (isCur) {
                    int g = rr + 3 + (int) (pulse * 9);
                    ctx.fill(x - g, y - g, x + g + 1, y + g + 1, (40 << 24) | b.color);
                    ctx.fill(x - g + 2, y - g + 2, x + g - 1, y + g - 1, (50 << 24) | b.color);
                }
                disk(ctx, x, y, rr, b.color, 255);
                disk(ctx, x - rr / 3, y - rr / 3, Math.max(1, rr / 2), 0xFFFFFF, 70);
                float ma = (float) t * 1.7f + b.phase;
                int mxp = x + (int) (Math.cos(ma) * (rr + 4));
                int myp = y + (int) (Math.sin(ma) * (rr + 4) * 0.6);
                ctx.fill(mxp, myp, mxp + 2, myp + 2, 0xDDFFFFFF);
            } else if (b.kind == 3) {
                ctx.fill(x, y, x + 1, y + 1, (200 << 24) | b.color);
            } else {
                int a = (int) (110 + 120 * tw);
                ctx.fill(x, y, x + 1, y + 1, (a << 24) | b.color);
                if (b.size > 1.7f) {
                    ctx.fill(x - 1, y, x + 2, y + 1, ((a / 2) << 24) | b.color);
                    ctx.fill(x, y - 1, x + 1, y + 2, ((a / 2) << 24) | b.color);
                }
            }

            if (!b.title.isEmpty()) {
                float dx = mx - b.sx;
                float dy = my - b.sy;
                float d2 = dx * dx + dy * dy;
                if (d2 < best) {
                    best = d2;
                    hover = b;
                }
            }
        }

        // падающая звезда
        if (shootT < 0f && now > nextShoot) {
            shootT = 0f;
            shootX = w * (0.35f + 0.6f * (float) Math.random());
            shootY = h * 0.05f * (float) Math.random();
        }
        if (shootT >= 0f) {
            shootT += dt;
            float hx = shootX - shootT * 280f;
            float hy = shootY + shootT * 150f;
            for (int i = 0; i < 16; i++) {
                int a = (int) (255 * (1f - i / 16f) * Math.max(0f, 1f - shootT / 0.9f));
                int x = (int) (hx + i * 5.2f);
                int y = (int) (hy - i * 2.8f);
                ctx.fill(x, y, x + 2, y + 1, (a << 24) | 0xFFFFFF);
            }
            if (shootT > 0.9f) {
                shootT = -1f;
                nextShoot = now + 3500 + (long) (Math.random() * 6000);
            }
        }

        // подпись
        ctx.drawTextWithShadow(font, "Созвездие", 14, 10, 0xFFC9A8FF);
        ctx.drawTextWithShadow(font, "звёзд " + MissionClient.DONE.size() + "  ·  миров "
                + MusicClient.TRACKS.size(), 14, 22, 0xFF8A7AB0);

        if (hover != null) {
            int x = Math.round(hover.sx);
            int y = Math.round(hover.sy);
            outline(ctx, x - 7, y - 7, x + 8, y + 8, 0xFFFFFFFF);
            tooltip(ctx, font, hover, mx, my);
        }

        boolean hov = closeBtn != null && closeBtn.isHovered();
        MusicHud.rounded(ctx, w - 60, 8, 52, 16, hov ? 0xFFC9A8FF : 0x886B54B0);
        MusicHud.rounded(ctx, w - 59, 9, 50, 14, hov ? 0xFF3A2570 : 0xFF1C1040);
        ctx.drawCenteredTextWithShadow(font, Text.literal("Закрыть"), w - 34, 12, 0xFFFFFFFF);
    }

    private void tooltip(DrawContext ctx, TextRenderer font, Body b, int mx, int my) {
        int tw = Math.max(font.getWidth(b.title), font.getWidth(b.sub));
        int iw = b.icon != null ? 20 : 0;
        int bw = tw + 16 + iw;
        int bh = 28;
        int x = Math.max(4, Math.min(mx + 12, this.width - bw - 4));
        int y = Math.max(4, Math.min(my + 12, this.height - bh - 4));
        MusicHud.rounded(ctx, x, y, bw, bh, 0xFFB388FF);
        MusicHud.rounded(ctx, x + 1, y + 1, bw - 2, bh - 2, 0xF0140A30);
        if (b.icon != null) {
            ctx.drawItem(b.icon, x + 5, y + 6);
        }
        ctx.drawTextWithShadow(font, b.title, x + 8 + iw, y + 5, 0xFFFFFFFF);
        ctx.drawTextWithShadow(font, b.sub, x + 8 + iw, y + 16, 0xFFC9A8FF);
    }

    private static void disk(DrawContext c, int cx, int cy, int r, int rgb, int alpha) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy + 0.5);
            c.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, (alpha << 24) | rgb);
        }
    }

    private static void outline(DrawContext c, int x1, int y1, int x2, int y2, int col) {
        c.fill(x1, y1, x2, y1 + 1, col);
        c.fill(x1, y2 - 1, x2, y2, col);
        c.fill(x1, y1, x1 + 1, y2, col);
        c.fill(x2 - 1, y1, x2, y2, col);
    }

    private static void line(DrawContext c, float x1, float y1, float x2, float y2, int argb) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        int steps = (int) (Math.max(Math.abs(dx), Math.abs(dy)) / 3f);
        if (steps > 120) {
            return;
        }
        for (int i = 0; i <= steps; i++) {
            float f = steps == 0 ? 0f : i / (float) steps;
            int x = (int) (x1 + dx * f);
            int y = (int) (y1 + dy * f);
            c.fill(x, y, x + 1, y + 1, argb);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
            }
