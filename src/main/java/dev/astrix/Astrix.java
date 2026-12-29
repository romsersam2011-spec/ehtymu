package dev.astrix;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.*;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class Astrix implements ClientModInitializer {
    public static long lastHit;
    public static KeyBinding zoomKey;
    private static LivingEntity victim;
    private int age;
    private final java.util.List<double[]> waves = new java.util.ArrayList<>();
    private boolean wasGround = true;

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.astrix.menu",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.create(Identifier.of("astrix", "main"))));
        HudElementRegistry.addLast(Identifier.of("astrix", "hud"), Hud::render);
        // свой крестик заменяет ванильный
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (ctx, tick) -> {
            if (!Config.on("Crosshair")) vanilla.render(ctx, tick);
        });
        // своя панель эффектов заменяет ванильные значки
        HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, vanilla -> (ctx, tick) -> {
            if (!Config.on("Potion Status")) vanilla.render(ctx, tick);
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.of("astrix", "hotbar"), Hud::hotbar);
        InventoryDoll.register();
        WorldEffects.register();
        FreeLook.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.astrix.freelook",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, menu.getCategory()));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.astrix.zoom",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, menu.getCategory()));
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && !player.isSpectator() && entity instanceof LivingEntity) {
                lastHit = System.currentTimeMillis();
                victim = (LivingEntity) entity;
                Combat.hit(player, (LivingEntity) entity);
                if (Config.on("Hit Sound")) player.playSound(sound(), .6f, 1);
                if (Config.on("Hit Particles")) {
                    int count = Integer.parseInt(Module.HIT_COUNT.values()[Config.opt(Module.HIT_COUNT)]);
                    ParticleEffect p = particle(Config.opt(Module.HIT_TYPE), Module.HIT_COLOR);
                    for (int i = 0; i < count; i++) {
                        spawn(p, entity.getX() + (Math.random() - .5) * entity.getWidth() * 1.5,
                                entity.getY() + Math.random() * entity.getHeight(),
                                entity.getZ() + (Math.random() - .5) * entity.getWidth() * 1.5);
                    }
                }
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            TitleMenu.replaceVanilla(client);
            while (menu.wasPressed()) client.setScreen(new MenuScreen());
            if (client.world == null || client.player == null || client.isPaused()) return;
            age++;
            FreeLook.tick(client);
            fullBright(client);
            world(client);
            Notifications.tick(client);
            Combat.tick(client);
            // прячем ванильную чёрную рамку, пока рисуем свою
            client.gameRenderer.setBlockOutlineEnabled(!Config.on("Block Outline"));
            effects(client);
        });
    }

    /** Ночное зрение только на клиенте; настоящий эффект от зелья не трогаем. */
    private static void fullBright(MinecraftClient mc) {
        var now = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
        boolean ours = now != null && now.isInfinite() && !now.shouldShowIcon();
        if (Config.on("FullBright")) {
            if (now == null) mc.player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
        } else if (ours) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
    }

    private static SoundEvent sound() {
        return switch (Config.opt(Module.SOUND)) {
            case 1 -> SoundEvents.ENTITY_ARROW_HIT_PLAYER;
            case 2 -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case 3 -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            default -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
        };
    }

    private void world(MinecraftClient mc) {
        if (Config.on("Time Changer")) {
            long[] times = {0, 6000, 12500, 18000};
            mc.world.setTime(mc.world.getTime(), times[Config.opt(Module.TIME)], false);
        }
        if (Config.on("Space Sky")) mc.world.setTime(mc.world.getTime(), 18000, false);
        if (Config.on("No Weather")) {
            mc.world.setRainGradient(0);
            mc.world.setThunderGradient(0);
        }
        if (victim == null) return;
        if (System.currentTimeMillis() - lastHit > 3000) victim = null;
        else if (victim.isDead()) {
            if (Config.on("Kill Effect")) kill(mc, victim);
            victim = null;
        }
    }

    private void effects(MinecraftClient mc) {
        var p = mc.player;
        boolean ground = p.isOnGround();
        if (!p.isInvisible() && !p.isSpectator()) {
            double dx = p.getX() - p.lastX, dz = p.getZ() - p.lastZ;
            boolean moving = dx * dx + dz * dz > 0.003;
            boolean sprintOnly = Config.opt(Module.TRAIL_MODE) == 1;
            if (Config.on("Walk Trail") && moving && ground && age % 2 == 0 && (!sprintOnly || p.isSprinting())) {
                trail(p);
            }
            if (Config.on("Jump Circle") && ground != wasGround && !p.getAbilities().flying) {
                waves.add(new double[]{p.getX(), p.getY() + .05, p.getZ(), age});
            }
        }
        waves();
        deathMarker(mc);
        wasGround = ground;

        LivingEntity t = Hud.lookTarget(mc);
        if (Config.on("Target Ring") && t != null && age % 2 == 0) {
            int style = Config.opt(Module.RING_STYLE);
            double r = t.getWidth() * .5 + .35;
            int points = style == 1 ? 10 : style >= 3 ? 12 : 3;
            for (int i = 0; i < points; i++) {
                double a = age * .15 + Math.PI * 2 * i / points;
                double rr = r, h = t.getHeight() * (.5 + .45 * Math.sin(age * .1));
                if (style == 1) h = t.getHeight() + .25;
                if (style == 2) h = t.getHeight() * ((age * .03 + i / 3.0) % 1);
                if (style == 3) { // сфера
                    double lat = Math.sin(i * 2.4 + age * .05);
                    rr = r * Math.sqrt(Math.max(0, 1 - lat * lat)) * 1.3;
                    h = t.getHeight() * (.5 + .55 * lat);
                }
                if (style == 4) h = t.getHeight() * .5 + Math.sin(a + i % 3 * 2.1) * r; // атом
                spawn(new DustParticleEffect(Config.color(Module.RING_COLOR), .7f),
                        t.getX() + Math.cos(a) * rr, t.getY() + h, t.getZ() + Math.sin(a) * rr);
            }
        }
    }

    private void trail(ClientPlayerEntity p) {
        ParticleEffect fx = particle(Config.opt(Module.TRAIL_TYPE), Module.TRAIL_COLOR);
        switch (Config.opt(Module.TRAIL_SHAPE)) {
            case 1 -> { // левый и правый след по очереди
                double yaw = Math.toRadians(p.getYaw()), side = age % 4 == 0 ? .2 : -.2;
                for (int i = -1; i <= 1; i++) spawn(fx, p.getX() + Math.cos(yaw) * side - Math.sin(yaw) * i * .08,
                        p.getY() + .05, p.getZ() + Math.sin(yaw) * side + Math.cos(yaw) * i * .08);
            }
            case 2 -> {
                for (int i = 0; i < 2; i++) {
                    double a = age * .5 + Math.PI * i;
                    spawn(fx, p.getX() + Math.cos(a) * .6, p.getY() + .2 + (age % 20) * .04, p.getZ() + Math.sin(a) * .6);
                }
            }
            default -> spawn(fx, p.getX() + (Math.random() - .5) * .4, p.getY() + .1, p.getZ() + (Math.random() - .5) * .4);
        }
    }

    /** Расходящиеся круги после прыжка и приземления. */
    private void waves() {
        waves.removeIf(w -> age - w[3] >= 10);
        int style = Config.opt(Module.JUMP_STYLE);
        double max = .9 + .5 * Config.opt(Module.JUMP_SIZE);
        var dust = new DustParticleEffect(Config.color(Module.JUMP_COLOR), .5f);
        for (double[] w : waves) {
            double grow = (age - w[3] + 1) / 10.0;
            if ((age - (int) w[3]) % 2 != 0) continue;
            for (int i = 0; i < 40; i++) {
                double a = Math.PI * 2 * i / 40, r = max * grow;
                if (style == 2) r *= .4 + .6 * i / 40.0;
                spawn(dust, w[0] + Math.cos(a) * r, w[1], w[2] + Math.sin(a) * r);
                if (style == 1) spawn(dust, w[0] + Math.cos(a) * r * .6, w[1], w[2] + Math.sin(a) * r * .6);
            }
        }
    }

    /** Световой столб на месте смерти, виден только тебе. */
    private void deathMarker(MinecraftClient mc) {
        var d = Combat.death;
        if (d == null || age % 5 != 0 || !Config.on("Death Point") || !d.isWithinDistance(mc.player.getBlockPos(), 96)) return;
        for (int i = 0; i < 24; i++) spawn(ParticleTypes.END_ROD, d.getX() + .5, d.getY() + i * .5, d.getZ() + .5);
    }

    private static void kill(MinecraftClient mc, LivingEntity v) {
        int style = Config.opt(Module.KILL_STYLE);
        ParticleEffect fx = switch (style) {
            case 1 -> ParticleTypes.END_ROD;
            case 2 -> ParticleTypes.SOUL;
            case 3 -> ParticleTypes.HEART;
            case 4 -> ParticleTypes.FIREWORK;
            default -> ParticleTypes.TOTEM_OF_UNDYING;
        };
        for (int i = 0; i < 70; i++) {
            double a = Math.random() * Math.PI * 2, speed = style == 1 ? .02 : Math.random() * .35;
            mc.particleManager.addParticle(fx, v.getX(), v.getY() + (style == 1 ? i * .08 : 1), v.getZ(),
                    Math.cos(a) * speed, style == 1 ? .05 : Math.random() * .5, Math.sin(a) * speed);
        }
    }

    private static ParticleEffect particle(int type, Module.Opt color) {
        return switch (type) {
            case 1 -> ParticleTypes.CRIT;
            case 2 -> ParticleTypes.HEART;
            case 3 -> ParticleTypes.FLAME;
            case 4 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 5 -> ParticleTypes.ENCHANTED_HIT;
            case 6 -> ParticleTypes.SNOWFLAKE;
            case 7 -> ParticleTypes.END_ROD;
            default -> new DustParticleEffect(Config.color(color), 1.1f);
        };
    }

    private static void spawn(ParticleEffect p, double x, double y, double z) {
        MinecraftClient.getInstance().particleManager.addParticle(p, x, y, z, 0, 0, 0);
    }
}
