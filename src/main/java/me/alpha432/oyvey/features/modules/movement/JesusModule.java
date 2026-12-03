/*
 * Adapted from Meteor Client's Jesus, Copyright (c) Meteor Development.
 * Modified for OyVey and Minecraft 1.21.11, 2026. GPL-3.0-only.
 */
package me.alpha432.oyvey.features.modules.movement;

import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;

public class JesusModule extends Module {
    private final Setting<Mode> water = mode("WaterMode", Mode.Solid);
    private final Setting<Mode> lava = mode("LavaMode", Mode.Solid);
    private final Setting<Boolean> dipBurning = bool("DipIfBurning", true);
    private final Setting<Boolean> dipResistant = bool("DipIfFireResistant", true);
    private final Setting<Boolean> dipSneak = bool("DipOnSneak", true);
    private final Setting<Boolean> dipFall = bool("DipOnFall", true);
    private final Setting<Integer> fallHeight = num("DipFallHeight", 4, 1, 40);

    public JesusModule() {
        super("Jesus", "Walk on water and lava (Meteor, adapted).", Category.MOVEMENT);
    }

    public boolean solid(BlockState state, BlockPos pos) {
        if (!isEnabled() || nullCheck() || mc.player.isSpectator() || mc.player.getAbilities().flying
                || mc.player.isPassenger() || mc.player.isSwimming()) return false;
        if (pos.getY() + 1 > mc.player.getBoundingBox().minY + 0.05) return false;
        boolean isWater = state.getFluidState().is(FluidTags.WATER);
        boolean isLava = state.getFluidState().is(FluidTags.LAVA);
        if (!isWater && !isLava) return false;
        if ((isWater ? water : lava).getValue() != Mode.Solid) return false;
        if (isWater && dipBurning.getValue() && mc.player.isOnFire()) return false;
        if (isLava && dipResistant.getValue() && mc.player.hasEffect(MobEffects.FIRE_RESISTANCE)) return false;
        return !(dipSneak.getValue() && mc.options.keyShift.isDown())
                && !(dipFall.getValue() && mc.player.fallDistance > fallHeight.getValue());
    }

    @Override
    public void onTick() {
        if (nullCheck() || mc.options.keyShift.isDown()) return;
        boolean rise = (mc.player.isInWater() && water.getValue() == Mode.Bob)
                || (mc.player.isInLava() && lava.getValue() == Mode.Bob);
        if (rise) mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.11, mc.player.getDeltaMovement().z);
    }

    public enum Mode { Solid, Bob, Ignore }
}
