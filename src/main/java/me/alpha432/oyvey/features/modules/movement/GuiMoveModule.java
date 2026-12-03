/*
 * Adapted from Meteor Client's GUIMove, Copyright (c) Meteor Development.
 * Modified for OyVey and Minecraft 1.21.11, 2026. GPL-3.0-only.
 */
package me.alpha432.oyvey.features.modules.movement;

import com.mojang.blaze3d.platform.InputConstants;
import me.alpha432.oyvey.features.gui.OyVeyGui;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.lwjgl.glfw.GLFW;

public class GuiMoveModule extends Module {
    private final Setting<Screens> screens = mode("Screens", Screens.Inventory);
    private final Setting<Boolean> jump = bool("Jump", true);
    private final Setting<Boolean> sneak = bool("Sneak", true);
    private final Setting<Boolean> sprint = bool("Sprint", true);
    private final Setting<Boolean> arrows = bool("ArrowsRotate", true);
    private final Setting<Float> speed = num("RotateSpeed", 4f, 0f, 20f);
    private boolean controlling;

    public GuiMoveModule() {
        super("GUIMove", "Move while inventory or ClickGUI is open (Meteor).", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (nullCheck()) return;
        boolean allowed = mc.screen != null && !(mc.screen instanceof ChatScreen)
                && ((screens.getValue() != Screens.GUI && mc.screen instanceof AbstractContainerScreen<?>)
                || (screens.getValue() != Screens.Inventory && mc.screen instanceof OyVeyGui));
        if (!allowed) {
            if (controlling) release();
            return;
        }
        controlling = true;
        update(mc.options.keyUp, true);
        update(mc.options.keyDown, true);
        update(mc.options.keyLeft, true);
        update(mc.options.keyRight, true);
        update(mc.options.keyJump, jump.getValue());
        update(mc.options.keyShift, sneak.getValue());
        update(mc.options.keySprint, sprint.getValue());
        if (arrows.getValue()) {
            long window = mc.getWindow().handle();
            float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
            if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT) == GLFW.GLFW_PRESS) yaw -= speed.getValue();
            if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT) == GLFW.GLFW_PRESS) yaw += speed.getValue();
            if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_UP) == GLFW.GLFW_PRESS) pitch -= speed.getValue();
            if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_DOWN) == GLFW.GLFW_PRESS) pitch += speed.getValue();
            mc.player.setYRot(yaw);
            mc.player.setXRot(Math.clamp(pitch, -90f, 90f));
        }
    }

    private void update(KeyMapping mapping, boolean enabled) {
        var key = InputConstants.getKey(mapping.saveString());
        boolean down = false;
        if (enabled && key.getValue() >= 0) {
            down = key.getType() == InputConstants.Type.MOUSE
                    ? GLFW.glfwGetMouseButton(mc.getWindow().handle(), key.getValue()) == GLFW.GLFW_PRESS
                    : InputConstants.isKeyDown(mc.getWindow(), key.getValue());
        }
        mapping.setDown(down);
    }

    private void release() {
        for (KeyMapping key : new KeyMapping[] { mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft,
                mc.options.keyRight, mc.options.keyJump, mc.options.keyShift, mc.options.keySprint }) key.setDown(false);
        controlling = false;
    }

    @Override
    public void onDisable() {
        if (controlling) release();
    }

    public enum Screens { GUI, Inventory, Both }
}
