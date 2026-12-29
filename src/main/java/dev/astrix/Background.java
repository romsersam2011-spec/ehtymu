package dev.astrix;

import java.util.Random;
import net.minecraft.client.gui.DrawContext;

/** Анимированные фоны, нарисованные прямоугольниками, без картинок. */
public final class Background {
    public static void render(DrawContext c) {
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        long t = System.currentTimeMillis() % 3_600_000;
        int style = Config.opt(Module.BG_STYLE);
        int[][] sky = {{0xFF02030A, 0xFF11153A}, {0xFF12041F, 0xFF2B0F45}, {0xFF020B14, 0xFF06281F},
                {0xFF1B1040, 0xFFE2663A}, {0xFF000000, 0xFF021A06}, {0xFF050414, 0xFF1A0B2E}};
        c.fillGradient(0, 0, w, h, sky[style][0], sky[style][1]);
        Random r = new Random(42);
        if (style == 1) { // облака туманности
            for (int i = 0; i < 70; i++) {
                int x = (int) (w * (.5 + r.nextGaussian() * .22)), y = (int) (h * (.5 + r.nextGaussian() * .2));
                int size = 12 + r.nextInt(40);
                Ui.round(c, x - size, y - size / 2, size * 2, size, i % 2 == 0 ? 0x109D4EDD : 0x103B82F6);
            }
        }
        if (style == 2) { // волны сияния
            for (int x = 0; x < w; x += 4) {
                int y = (int) (h * .3 + Math.sin(x * .02 + t * .001) * 22 + Math.sin(x * .007 - t * .0006) * 30);
                c.fillGradient(x, y - 50, x + 4, y, 0x0022C55E, 0x6022C55E);
                c.fillGradient(x, y, x + 4, y + 25, 0x6022C55E, 0x0022D3EE);
            }
        }
        if (style == 4) { // падающие столбцы
            for (int x = 2; x < w; x += 9) {
                int speed = 30 + r.nextInt(70);
                int head = (int) ((t * speed / 1000 + r.nextInt(2000)) % (h + 90));
                c.fillGradient(x, head - 70, x + 2, head, 0x0022C55E, 0xC022C55E);
                c.fill(x, head, x + 2, head + 3, 0xFFCCFFCC);
            }
            return;
        }
        if (style == 5) { // пульсирующее солнце с лучами и планетой
            int cx = w * 3 / 4, cy = h / 3, sun = 26 + (int) (3 * Math.sin(t * .002));
            for (int i = 0; i < 16; i++) {
                double a = Math.PI / 8 * i + t * .0002, len = sun * (1.8 + .4 * Math.sin(t * .003 + i));
                for (int d = sun; d < len; d += 2)
                    c.fill(cx + (int) (Math.cos(a) * d), cy + (int) (Math.sin(a) * d),
                            cx + (int) (Math.cos(a) * d) + 2, cy + (int) (Math.sin(a) * d) + 2, 0x60FFB347);
            }
            for (int k = 3; k >= 0; k--) {
                int size = sun + k * 6;
                for (int dy = -size; dy <= size; dy++) {
                    int half = (int) Math.sqrt(size * size - dy * dy);
                    c.fill(cx - half, cy + dy, cx + half, cy + dy + 1, k == 0 ? 0xFFFFD166 : 0x22FF8C42);
                }
            }
            int px = cx + (int) (Math.cos(t * .0004) * 90), py = cy + (int) (Math.sin(t * .0004) * 35);
            Ui.round(c, px - 6, py - 6, 12, 12, 0xFF60A5FA);
        }
        for (int i = 0; i < 180; i++) { // мерцающие звёзды, медленно плывут
            int size = r.nextInt(12) == 0 ? 2 : 1;
            int x = (int) ((r.nextInt(w) + t / (size == 2 ? 90 : 220)) % w), y = r.nextInt(h);
            int alpha = (int) (150 + 100 * Math.sin(t * .002 + i));
            c.fill(x, y, x + size, y + size, alpha << 24 | 0xFFFFFF);
        }
        if (style == 0) { // падающая звезда раз в 4 секунды
            float p = (t % 4000) / 700f;
            if (p < 1) {
                Random s = new Random(t / 4000);
                int x = s.nextInt(w) + (int) (p * 120), y = s.nextInt(h / 2 + 1) + (int) (p * 60);
                for (int i = 0; i < 20; i++)
                    c.fill(x - i * 2, y - i, x - i * 2 + 2, y - i + 1, (255 - i * 12) << 24 | 0xFFFFFF);
            }
        }
    }
}
