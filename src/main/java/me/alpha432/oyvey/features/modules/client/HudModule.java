package me.alpha432.oyvey.features.modules.client;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.event.impl.input.MouseInputEvent;
import me.alpha432.oyvey.event.impl.render.Render2DEvent;
import me.alpha432.oyvey.event.system.Subscribe;
import me.alpha432.oyvey.features.gui.HudEditorScreen;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.render.RenderUtil;
import net.minecraft.client.gui.screens.ChatScreen;
import org.joml.Vector2f;

import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;

public abstract class HudModule extends Module {
    public final Setting<Vector2f> pos = vec2f("Position", 0.5f, 0.5f);

    private float dragX, dragY, width, height;
    private boolean dragging, button;

    public HudModule(String name, String description, float width, float height) {
        super(name, description, Category.HUD);
        this.width = width;
        this.height = height;
    }

    public float getX() {
        return mc.getWindow().getGuiScaledWidth() * pos.getValue().x();
    }

    public float getY() {
        float heightWithChat = mc.getWindow().getGuiScaledHeight() - 14;
        float baseY = mc.getWindow().getGuiScaledHeight() * pos.getValue().y();
        float combined = baseY + getHeight();

        if (mc.screen instanceof ChatScreen) {
            baseY = Math.min(combined, heightWithChat) - getHeight();
        }
        return baseY;
    }

    @Subscribe
    public void onRender2DHud(Render2DEvent e) {
        render(e);
    }

    @Subscribe
    public void onMouse(MouseInputEvent e) {
        if (!(mc.screen instanceof HudEditorScreen editor) || nullCheck() || e.getButton() != GLFW_MOUSE_BUTTON_LEFT) return;

        if (e.getAction() == 0) {
            button = false;
            dragging = false;
            if (editor.currentDragging == this) editor.currentDragging = null;
        }

        if (e.getAction() == 1 && isHovering()
                && editor.getComponents().stream().noneMatch(panel -> panel.contains(getMouseX(), getMouseY()))) {
            button = true;
        }
    }

    protected void render(Render2DEvent e) {
        if (!(mc.screen instanceof HudEditorScreen) || nullCheck()) return;

        float x = getX();
        float y = getY();

        if (button) {
            if (!dragging && isHovering() && HudEditorScreen.getInstance().currentDragging == null) {
                dragX = getMouseX() - x;
                dragY = getMouseY() - y;
                dragging = true;
                HudEditorScreen.getInstance().currentDragging = this;
            }

            if (dragging) {
                float finalX = Math.clamp(getMouseX() - dragX, 0, Math.max(0, mc.getWindow().getGuiScaledWidth() - width));
                float finalY = Math.clamp(getMouseY() - dragY, 0, Math.max(0, mc.getWindow().getGuiScaledHeight() - height));

                pos.setValue(new Vector2f(finalX, finalY)
                        .div(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
                x = getX();
                y = getY();
            }
        } else {
            dragging = false;
        }

        boolean shouldDrawDescription = isHovering() && !HudEditorScreen.getInstance().anyHover;
        if (HudEditorScreen.getInstance().currentDragging != null) {
            shouldDrawDescription = HudEditorScreen.getInstance().currentDragging == this;
        }

        if (shouldDrawDescription) {
            int textWidth = mc.font.width(getName());
            int textHeight = mc.font.lineHeight;
            float textX = x + width + 5;
            if (textX + textWidth > mc.getWindow().getGuiScaledWidth()) {
                textX = x - 5 - textWidth;
            }
            e.getContext().drawString(mc.font, getName(),
                    (int) textX, (int) (y + height / 2f - textHeight / 2f), -1);
            HudEditorScreen.getInstance().anyHover = true;
        }

        RenderUtil.rect(e.getContext(),
                x - 1, y - 1, x + width + 1, y + height + 1,
                OyVey.colorManager.getColor().getRGB(), 1.0f);
    }

    public int getMouseX() {
        return (int) (mc.mouseHandler.xpos() / mc.getWindow().getGuiScale());
    }

    public int getMouseY() {
        return (int) (mc.mouseHandler.ypos() / mc.getWindow().getGuiScale());
    }

    public void setBounds(float x, float y, float width, float height) {
        this.width = width;
        this.height = height;
        pos.setValue(new Vector2f(x, y)
                .div(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
    }

    public boolean isHovering() {
        return isHovering(getMouseX(), getMouseY());
    }

    public boolean isHovering(int mouseX, int mouseY) {
        float x = getX();
        float y = getY();

        return mouseX >= x - 1 && mouseX <= x + width + 1 &&
                mouseY >= y - 1 && mouseY <= y + height + 1;
    }

    public float getWidth() {
        return width;
    }

    public float getHeight() {
        return height;
    }

    public void setWidth(float width) {
        this.width = width;
    }

    public void setHeight(float height) {
        this.height = height;
    }
}
