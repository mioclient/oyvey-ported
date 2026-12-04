package me.alpha432.oyvey.features.modules.hud;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.event.impl.render.Render2DEvent;
import me.alpha432.oyvey.features.gui.HudEditorScreen;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.modules.client.HudModule;
import me.alpha432.oyvey.features.settings.Setting;
import org.joml.Vector2f;

import java.util.Comparator;
import java.util.List;

public class ArrayListHudModule extends HudModule {
    private final Setting<Alignment> alignment = mode("Alignment", Alignment.Right);
    private final Setting<Order> order = mode("Order", Order.LongestFirst);
    private final Setting<Boolean> background = bool("Background", true);

    public ArrayListHudModule() {
        super("ArrayList", "Shows enabled modules marked as Drawn", 70, 13);
        pos.getDefaultValue().set(0.98f, 0.02f);
        pos.reset();
        drawn.setValueNoEvent(false);
    }

    @Override
    public float getX() {
        return Math.clamp(super.getX(), 0, Math.max(0, mc.getWindow().getGuiScaledWidth() - getWidth()));
    }

    @Override
    public float getY() {
        return Math.clamp(super.getY(), 0, Math.max(0, mc.getWindow().getGuiScaledHeight() - getHeight()));
    }

    @Override
    protected void render(Render2DEvent event) {
        if (nullCheck()) return;

        Comparator<Row> byWidth = Comparator.comparingInt(Row::nameWidth);
        if (order.getValue() == Order.LongestFirst) byWidth = byWidth.reversed();
        List<Row> rows = OyVey.moduleManager.stream()
                .filter(module -> module.isEnabled() && module.isDrawn() && !module.hidden)
                .map(this::row)
                .sorted(byWidth.thenComparing(Row::name, String.CASE_INSENSITIVE_ORDER))
                .toList();

        if (rows.isEmpty()) {
            if (!(mc.screen instanceof HudEditorScreen)) return;
            rows = List.of(new Row("ArrayList", "ArrayList", mc.font.width("ArrayList"), mc.font.width("ArrayList")));
        }

        int rowHeight = mc.font.lineHeight + 4;
        int width = rows.stream().mapToInt(Row::width).max().orElseThrow() + 10;
        setWidth(width);
        setHeight(rows.size() * rowHeight);
        super.render(event);

        int x = (int) getX();
        int y = (int) getY();
        int color = OyVey.colorManager.getColor().getRGB() | 0xFF000000;
        boolean right = alignment.getValue() == Alignment.Right;
        for (Row row : rows) {
            int rowWidth = row.width() + 10;
            int left = right ? x + width - rowWidth : x;
            if (background.getValue()) {
                int edge = right ? left + rowWidth - 2 : left;
                event.getContext().fill(left, y, left + rowWidth, y + rowHeight, 0xA0101319);
                event.getContext().fill(edge, y, edge + 2, y + rowHeight, color);
            }
            event.getContext().drawString(mc.font, row.label(), left + 5, y + 2, color);
            y += rowHeight;
        }
    }

    private Row row(Module module) {
        String label = module.getFullArrayString();
        String name = module.getDisplayName();
        return new Row(name, label, mc.font.width(name), mc.font.width(label));
    }

    private record Row(String name, String label, int nameWidth, int width) {}

    public enum Alignment { Left, Right }

    public enum Order { ShortestFirst, LongestFirst }
}
