package dev.astrix;

import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class MenuScreen extends Screen {
    private static int category;
    private final Map<String, Float> slide = new HashMap<>();
    private final Set<String> open = new HashSet<>();
    private String query = "";
    private int px, py, pw, ph, scroll, maxScroll;
    private float appear;

    public MenuScreen() { super(Text.literal("ASTRIX VISUALS")); }

    @Override
    protected void init() {
        pw = Math.min(420, width - 10);
        ph = Math.min(260, height - 10);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        TextFieldWidget search = new TextFieldWidget(textRenderer, px + pw - 130, py + 8, 120, 16, Text.literal("Поиск"));
        search.setPlaceholder(Text.literal("Поиск..."));
        search.setText(query);
        search.setChangedListener(s -> { query = s; scroll = 0; });
        addDrawableChild(search);
    }

    private List<Module> shown() {
        String q = query.toLowerCase(Locale.ROOT).trim();
        return Module.ALL.stream().filter(m -> q.isEmpty()
                ? m.category().equals(Module.CATEGORIES[category])
                : (m.id() + " " + m.description()).toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {
        if (category == 5 && Config.on("Background")) Background.render(c);
        else c.fill(0, 0, width, height, 0x90000000);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        appear = Math.min(1, appear + delta * .25f);
        int accent = Config.color();
        Ui.round(c, px, py, pw, ph, 0xF0101018);
        Ui.round(c, px, py, 102, ph, 0xFF181824);
        c.drawTextWithShadow(textRenderer, "ASTRIX", px + 14, py + 12, accent);
        for (int i = 0; i < Module.CATEGORIES.length; i++) {
            int y = py + 30 + i * 18;
            boolean selected = i == category && query.isEmpty();
            if (selected || inside(mx, my, px + 6, y, 90, 16)) Ui.round(c, px + 6, y, 90, 16, selected ? 0xFF2A2A3C : 0xFF20202E);
            if (selected) c.fill(px + 6, y + 3, px + 9, y + 13, accent);
            c.drawTextWithShadow(textRenderer, Module.CATEGORIES[i], px + 14, y + 4, selected ? -1 : 0xFFAAAAAA);
        }
        Ui.round(c, px + 6, py + ph - 64, 90, 18, inside(mx, my, px + 6, py + ph - 64, 90, 18) ? 0xFF2A2A3C : 0xFF20202E);
        c.drawCenteredTextWithShadow(textRenderer, "Расположение", px + 51, py + ph - 59, accent);
        c.drawTextWithShadow(textRenderer, "Цвет", px + 12, py + ph - 38, 0xFFAAAAAA);
        for (int i = 0; i < Config.COLORS.length; i++) {
            int x = px + 9 + i * 14, y = py + ph - 24;
            if (i == Config.colorIndex()) Ui.round(c, x - 2, y - 2, 15, 15, -1);
            Ui.round(c, x, y, 11, 11, 0xFF000000 | Config.COLORS[i]);
        }

        Ui.round(c, px + 110, py + 8, 72, 16, 0xFF20202E);
        c.drawCenteredTextWithShadow(textRenderer, "Профиль " + Config.profile(), px + 146, py + 12, accent);

        int x = px + 110, w = pw - 118, top = py + 32, y = top - scroll + (int) ((1 - appear) * 20);
        c.enableScissor(x, top, x + w, py + ph - 8);
        for (Module m : shown()) {
            boolean on = Config.on(m.id());
            Ui.round(c, x, y, w, 32, inside(mx, my, x, y, w, 32) ? 0xFF262638 : 0xFF1C1C2A);
            boolean mod = m.id().startsWith("mod:");
            c.drawTextWithShadow(textRenderer, mod ? m.id().substring(4) : m.id(), x + 8, y + 6, -1);
            c.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(m.description(), w - 70), x + 8, y + 18, 0xFF9999AA);
            if (!m.options().isEmpty()) c.drawTextWithShadow(textRenderer, open.contains(m.id()) ? "▲" : "▼", x + w - 52, y + 12, accent);
            // переключатель: зелёный квадрат справа = вкл, красный слева = выкл
            if (mod) { // сторонний мод: только показываем, установлен ли
                boolean loaded = FabricLoader.getInstance().isModLoaded(m.id().substring(4));
                String state = loaded ? "есть" : "нет";
                c.drawTextWithShadow(textRenderer, state, x + w - 8 - textRenderer.getWidth(state), y + 12,
                        loaded ? 0xFF22C55E : 0xFFEF4444);
                y += 36;
                continue;
            }
            float goal = on ? 1 : 0;
            float pos = slide.getOrDefault(m.id(), goal);
            pos += (goal - pos) * Math.min(1, delta * .45f);
            slide.put(m.id(), pos);
            int tx = x + w - 38;
            Ui.round(c, tx, y + 9, 30, 14, on ? 0xFF14532D : 0xFF4C1D1D);
            Ui.round(c, tx + 2 + Math.round(16 * pos), y + 11, 10, 10, on ? 0xFF22C55E : 0xFFEF4444);
            y += 36;
            if (open.contains(m.id())) for (Module.Opt o : m.options()) {
                Ui.round(c, x + 10, y, w - 10, 18, inside(mx, my, x + 10, y, w - 10, 18) ? 0xFF2A2A3C : 0xFF161622);
                c.drawTextWithShadow(textRenderer, o.label(), x + 18, y + 5, 0xFFBBBBCC);
                String v = "< " + o.values()[Config.opt(o)] + " >";
                c.drawTextWithShadow(textRenderer, v, x + w - 8 - textRenderer.getWidth(v), y + 5, accent);
                y += 20;
            }
        }
        c.disableScissor();
        maxScroll = Math.max(0, y + scroll - (py + ph - 8));
        scroll = Math.min(scroll, maxScroll);
        super.render(c, mx, my, delta);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        double mx = click.x(), my = click.y();
        boolean right = click.button() == 1;
        for (int i = 0; i < Module.CATEGORIES.length; i++) {
            if (inside(mx, my, px + 6, py + 30 + i * 18, 90, 16)) {
                category = i; scroll = 0; query = ""; clearAndInit(); return true;
            }
        }
        if (inside(mx, my, px + 6, py + ph - 64, 90, 18)) { client.setScreen(new HudEditScreen()); return true; }
        for (int i = 0; i < Config.COLORS.length; i++) {
            if (inside(mx, my, px + 9 + i * 14, py + ph - 24, 12, 12)) { Config.setColor(i); return true; }
        }
        if (inside(mx, my, px + 110, py + 8, 72, 16)) {
            Config.nextProfile();
            Optimizer.apply(client);
            return true;
        }
        int x = px + 110, w = pw - 118, y = py + 32 - scroll;
        if (!inside(mx, my, x, py + 32, w, ph - 40)) return false;
        for (Module m : shown()) {
            if (inside(mx, my, x, y, w, 32)) {
                // правый клик или стрелка открывают настройки, остальное переключает
                if (!m.options().isEmpty() && (right || inside(mx, my, x + w - 58, y, 18, 32))) {
                    if (!open.remove(m.id())) open.add(m.id());
                } else if (!m.id().startsWith("mod:")) {
                    Config.toggle(m.id());
                    Optimizer.apply(client);
                }
                return true;
            }
            y += 36;
            if (open.contains(m.id())) for (Module.Opt o : m.options()) {
                if (inside(mx, my, x + 10, y, w - 10, 18)) { Config.cycle(o, right ? -1 : 1); return true; }
                y += 20;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (vertical * 20)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() { return false; }
}
