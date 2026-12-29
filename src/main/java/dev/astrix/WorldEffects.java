package dev.astrix;

import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/** Обводка блока и космос на небе, нарисованные линиями и точками в мире. */
public final class WorldEffects {
    public static void register() {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null || mc.player == null) return;
            if (Config.on("Block Outline") && !mc.options.hudHidden) outline(mc);
            if (Config.on("Space Sky") && mc.world.getRegistryKey() == net.minecraft.world.World.OVERWORLD) sky(mc);
        });
    }

    private static void outline(MinecraftClient mc) {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        var pos = hit.getBlockPos();
        var shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) return;
        Box box = shape.getBoundingBox().offset(pos).expand(.003);
        int color = Config.color(Module.OUTLINE_COLOR), fill = 0x40000000 | color & 0xFFFFFF;
        DrawStyle style = switch (Config.opt(Module.OUTLINE_STYLE)) {
            case 1 -> DrawStyle.stroked(color, 2.5f);
            case 2 -> DrawStyle.stroked(color, 6f);
            default -> DrawStyle.filledAndStroked(color, 2.5f, fill);
        };
        GizmoDrawing.box(box, style);
    }

    /** Точка на небесной сфере вокруг камеры: az по кругу, el вверх (радианы). */
    private static Vec3d at(Vec3d eye, double dist, double az, double el) {
        return eye.add(Math.cos(el) * Math.cos(az) * dist, Math.sin(el) * dist, Math.cos(el) * Math.sin(az) * dist);
    }

    private static void sky(MinecraftClient mc) {
        Vec3d eye = mc.player.getCameraPosVec(mc.getRenderTickCounter().getTickProgress(false));
        double dist = mc.options.getViewDistance().getValue() * 16 * 1.5; // дальше гор, ближе дальней границы
        double t = (System.currentTimeMillis() % 3_600_000) / 1000.0;
        int style = Config.opt(Module.SKY_STYLE);
        Random r = new Random(7);
        for (int i = 0; i < 450; i++) { // мерцающие звёзды, медленно вращаются
            double az = r.nextDouble() * Math.PI * 2 + t * .004, el = Math.asin(.05 + .95 * r.nextDouble());
            int alpha = (int) (170 + 80 * Math.sin(t * 2 + i));
            int rgb = i % 9 == 0 ? 0x9DD6FF : i % 13 == 0 ? 0xFFD9A0 : 0xFFFFFF;
            GizmoDrawing.point(at(eye, dist, az, el), alpha << 24 | rgb, i % 11 == 0 ? 4 : 2);
        }
        if (style >= 1) { // туманность: полоса мягких пятен через всё небо
            for (int i = 0; i < 160; i++) {
                double az = i / 160.0 * Math.PI * 2 + t * .004;
                double el = .65 + .35 * Math.sin(az * 2) + r.nextGaussian() * .09;
                GizmoDrawing.point(at(eye, dist, az, el), i % 3 == 0 ? 0x183B82F6 : 0x189D4EDD, 24 + r.nextInt(30));
            }
        }
        // падающая звезда раз в 6 секунд
        double fall = t % 6 / .8;
        if (fall < 1) {
            double az = new Random((long) (t / 6)).nextDouble() * Math.PI * 2 + fall * .4, el = 1 - fall * .35;
            GizmoDrawing.line(at(eye, dist, az - .08, el + .07), at(eye, dist, az, el), 0xE0FFFFFF, 2f);
        }
        if (style == 2) {
            double az = t * .01, el = .7;
            Vec3d sun = at(eye, dist, az, el);
            for (int i = 0; i < 12; i++) {
                double a = Math.PI / 6 * i + t * .3, len = .13 + .03 * Math.sin(t * 3 + i);
                GizmoDrawing.line(sun, at(eye, dist, az + Math.cos(a) * len, el + Math.sin(a) * len), 0x90FFB347, 3f);
            }
            GizmoDrawing.point(sun, 0x50FF8C42, 70 + (float) (8 * Math.sin(t * 2)));
            GizmoDrawing.point(sun, 0xFFFFD166, 44);
            GizmoDrawing.point(at(eye, dist, az + 2.6, .5), 0xFF60A5FA, 30);
        }
    }
}
