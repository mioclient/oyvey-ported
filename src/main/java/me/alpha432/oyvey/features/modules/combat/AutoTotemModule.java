/*
 * Adapted from Meteor Client's AutoTotem, Copyright (c) Meteor Development.
 * Modified for OyVey and Minecraft 1.21.11, 2026. GPL-3.0-only.
 */
package me.alpha432.oyvey.features.modules.combat;

import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;

public class AutoTotemModule extends Module {
    private final Setting<Mode> mode = mode("Mode", Mode.Smart);
    private final Setting<Integer> delay = num("Delay", 0, 0, 20);
    private final Setting<Integer> health = num("Health", 10, 0, 36);
    private final Setting<Boolean> elytra = bool("Elytra", true);
    private final Setting<Boolean> fall = bool("Fall", true);
    private final Setting<Boolean> explosion = bool("Explosion", true);
    private int ticks;

    public AutoTotemModule() {
        super("AutoTotem", "Automatically equips a totem in your offhand (Meteor).", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (nullCheck() || mc.gameMode == null || mc.player.containerMenu != mc.player.inventoryMenu
                || !mc.player.containerMenu.getCarried().isEmpty()) return;
        if (ticks++ < delay.getValue()) return;
        ticks = 0;
        float currentHealth = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        boolean low = currentHealth <= health.getValue();
        boolean falling = fall.getValue() && mc.player.fallDistance - 3 >= currentHealth;
        boolean flying = elytra.getValue() && mc.player.isFallFlying();
        boolean explosive = false;
        if (explosion.getValue()) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof EndCrystal) || !entity.isAlive()) continue;
                double distance = entity.position().distanceTo(mc.player.position()) / 12;
                if (distance > 1) continue;
                double impact = 1 - distance;
                // Upper bound (hard difficulty, no armour, no blocks).
                double damage = Math.floor((impact * impact + impact) * 42 + 1) * 1.5;
                if (currentHealth - damage <= health.getValue()) { explosive = true; break; }
            }
        }
        if (mode.getValue() != Mode.Strict && !low && !falling && !flying && !explosive) return;
        if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
        for (int i = 0; i < 36; i++) {
            if (!mc.player.getInventory().getItem(i).is(Items.TOTEM_OF_UNDYING)) continue;
            int slot = i < 9 ? i + 36 : i;
            // SWAP button 40 is the offhand; it avoids putting anything on the cursor.
            mc.gameMode.handleInventoryMouseClick(0, slot, 40, ClickType.SWAP, mc.player);
            return;
        }
    }

    public enum Mode { Smart, Strict }
}
