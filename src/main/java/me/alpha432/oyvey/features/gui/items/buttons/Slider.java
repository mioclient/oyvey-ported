package me.alpha432.oyvey.features.gui.items.buttons;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.features.gui.OyVeyGui;
import me.alpha432.oyvey.features.gui.Widget;
import me.alpha432.oyvey.features.modules.client.ClickGuiModule;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.render.RenderUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

public class Slider extends Button {
    private final Number min;
    private final Number max;
    private final double difference;

    public Setting<Number> setting;

    private final StringBuilder input = new StringBuilder();
    private boolean dragging;
    private boolean isListening = false;

    public Slider(Setting<Number> setting) {
        super(setting.getName());
        this.setting = setting;
        this.min = setting.getMin();
        this.max = setting.getMax();
        this.difference = max.doubleValue() - min.doubleValue();
        this.width = 15;
    }

    @Override
    public void drawScreen(GuiGraphics context, int mouseX, int mouseY, float partialTicks) {
        this.dragSetting(mouseX, mouseY);

        RenderUtil.rect(context, this.x, this.y, this.x + (float) this.width + 7.4f, this.y + (float) this.height - 0.5f, !(this.dragging || this.isHovering(mouseX, mouseY)) ? 0x11555555 : -2007673515);
        RenderUtil.rect(context, this.x, this.y, (this.setting.getValue()).floatValue() <= this.min.floatValue() ? this.x : this.x + ((float) this.width + 7.4f) * this.partialMultiplier(), this.y + (float) this.height - 0.5f, !(this.dragging || this.isHovering(mouseX, mouseY)) ? OyVey.colorManager.getColorWithAlpha(y, ClickGuiModule.getInstance().color.getValue().getAlpha()) : OyVey.colorManager.getColorWithAlpha(y, ClickGuiModule.getInstance().topColor.getValue().getAlpha()));

        String value = isListening ? input + "_" : String.valueOf(setting.getValue());

        drawString(context, this.getName() + " " + ChatFormatting.GRAY + value, this.x + 2.3f, this.y - 1.7f - OyVeyGui.getClickGui().getTextOffset(), -1);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.isHovering(mouseX, mouseY) && mouseButton == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            isListening = !isListening;
            if (isListening) dragging = false;
            input.setLength(0);
            input.append(setting.getValue());
            return;
        }

        if (isListening) return;

        super.mouseClicked(mouseX, mouseY, mouseButton);

        if (this.isHovering(mouseX, mouseY) && mouseButton == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            this.dragging = true;
            this.setSettingFromX(mouseX);
        }
    }

    @Override
    public void onKeyTyped(String typedChar, int keyCode) {
        if (!isListening) return;

        for (char c : typedChar.toCharArray()) {
            if (canAppend(c)) {
                input.append(Character.toLowerCase(c));
            }
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int releaseButton) {
        if (releaseButton == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = false;
        }
    }

    @Override
    public void onKeyPressed(int key) {
        if (!isListening) return;

        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> enterNumber();
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (!input.isEmpty()) {
                    input.setLength(Math.max(input.length() - 1, 0));
                }
            }
            case GLFW.GLFW_KEY_ESCAPE -> {
                isListening = false;
                input.setLength(0);
            }
        }
    }

    private boolean canAppend(char c) {
        String text = input.toString().toLowerCase();
        int exponent = text.indexOf('e');
        char last = text.isEmpty() ? 0 : text.charAt(text.length() - 1);

        if (Character.isDigit(c)) return true;

        return switch (c) {
            case '-' -> (text.isEmpty() && min.doubleValue() < 0) || last == 'e';
            case '.' -> !(setting.getValue() instanceof Integer) && !text.contains(".") && exponent == -1;
            case 'e' -> exponent == -1 && Character.isDigit(last);
            default -> false;
        };
    }

    private void enterNumber() {
        try {
            String input = this.input.toString();
            if (this.input.isEmpty() || input.equals("-") || input.equals(".")) {
                return;
            }

            if (setting.getValue() instanceof Integer) {
                double value = Double.parseDouble(input);

                if (!Double.isFinite(value) || value != Math.rint(value)) return;

                setting.setValue((int) Math.clamp(value, min.doubleValue(), max.doubleValue()));

            } else if (setting.getValue() instanceof Float) {
                float value = Float.parseFloat(input);

                if (!Float.isFinite(value)) return;

                value = Math.clamp(value, min.floatValue(), max.floatValue());

                setting.setValue(value);

            } else {
                double value = Double.parseDouble(input);

                if (!Double.isFinite(value)) return;

                value = Math.clamp(value, min.doubleValue(), max.doubleValue());

                setting.setValue(value);
            }

            isListening = false;
            this.input.setLength(0);
        } catch (NumberFormatException ignored) {
            // Keep listening so the input can be corrected.
        }
    }

    @Override
    public boolean isHovering(int mouseX, int mouseY) {
        for (Widget widget : OyVeyGui.getClickGui().getComponents()) {
            if (widget.drag) return false;
        }

        return mouseX >= this.getX()
                && mouseX <= this.getX() + this.getWidth() + 8
                && mouseY >= this.getY()
                && mouseY < this.getY() + this.height;
    }

    @Override
    public void update() {
        this.setHidden(!this.setting.isVisible());
    }

    private void dragSetting(int mouseX, int mouseY) {
        if (this.dragging) {
            this.setSettingFromX(mouseX);
        }
    }

    private void setSettingFromX(int mouseX) {
        double percent = Math.clamp(((double) mouseX - this.x) / (this.width + 7.4), 0.0,1.0);

        double result = min.doubleValue() + difference * percent;

        if (setting.getValue() instanceof Double) {
            setting.setValue(Math.round(result * 10.0) / 10.0);
        } else if (setting.getValue() instanceof Float) {
            setting.setValue((float) (Math.round(result * 10.0) / 10.0));
        } else if (setting.getValue() instanceof Integer) {
            setting.setValue((int) Math.round(result));
        }
    }

    private float partialMultiplier() {
        if (difference == 0) return 0;

        return (float) Math.clamp((setting.getValue().doubleValue() - min.doubleValue()) / difference, 0.0, 1.0);
    }
}