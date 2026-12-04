package me.alpha432.oyvey.features.modules.player;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.event.impl.entity.player.TickEvent;
import me.alpha432.oyvey.event.system.Subscribe;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public class VelocityModule extends Module {
    private final Setting<Boolean> knockback = bool("Knockback", true);
    private final Setting<Double> knockbackHorizontal = multiplier("KnockbackHorizontal", knockback);
    private final Setting<Double> knockbackVertical = multiplier("KnockbackVertical", knockback);
    private final Setting<Boolean> explosions = bool("Explosions", true);
    private final Setting<Double> explosionsHorizontal = multiplier("ExplosionsHorizontal", explosions);
    private final Setting<Double> explosionsVertical = multiplier("ExplosionsVertical", explosions);
    private final Setting<Boolean> liquids = bool("Liquids", true);
    private final Setting<Double> liquidsHorizontal = multiplier("LiquidsHorizontal", liquids);
    private final Setting<Double> liquidsVertical = multiplier("LiquidsVertical", liquids);
    private final Setting<Boolean> entityPush = bool("EntityPush", true);
    private final Setting<Double> entityPushAmount = multiplier("EntityPushAmount", entityPush);
    private final Setting<Boolean> blocks = bool("Blocks", true);
    private final Setting<Boolean> sinking = bool("Sinking", false);
    private final Setting<Boolean> fishing = bool("Fishing", false);

    public VelocityModule() {
        super("Velocity", "Adjusts the movement you receive from external forces", Category.PLAYER);
    }

    private Setting<Double> multiplier(String name, Setting<Boolean> enabled) {
        return register(new Setting<>(name, 0.0, 0.0, 1.0, value -> enabled.getValue()));
    }

    public static VelocityModule activeFor(Entity entity) {
        if (entity == null || entity != mc.player || OyVey.moduleManager == null) return null;
        VelocityModule module = OyVey.moduleManager.getModuleByClass(VelocityModule.class);
        return module != null && module.isEnabled() ? module : null;
    }

    public Vec3 entityMotion(Vec3 current, Vec3 incoming) {
        return knockback.getValue()
                ? current.add(scale(incoming.subtract(current), knockbackHorizontal, knockbackVertical))
                : incoming;
    }

    public Vec3 explosionPush(Vec3 push) {
        return explosions.getValue() ? scale(push, explosionsHorizontal, explosionsVertical) : push;
    }

    public Vec3 liquidMotion(Vec3 current, Vec3 next) {
        return liquids.getValue()
                ? current.add(scale(next.subtract(current), liquidsHorizontal, liquidsVertical))
                : next;
    }

    public double entityPushFactor() {
        return entityPush.getValue() ? entityPushAmount.getValue() : 1;
    }

    public boolean preventsBlockPush() {
        return blocks.getValue();
    }

    public boolean preventsFishingPull() {
        return fishing.getValue();
    }

    private Vec3 scale(Vec3 vector, Setting<Double> horizontal, Setting<Double> vertical) {
        return vector.multiply(horizontal.getValue(), vertical.getValue(), horizontal.getValue());
    }

    @Subscribe
    private void onTick(TickEvent.Post event) {
        if (nullCheck() || !sinking.getValue() || mc.options.keyJump.isDown() || mc.options.keyShift.isDown()) return;
        Vec3 motion = mc.player.getDeltaMovement();
        if (motion.y < 0 && (mc.player.isInWater() || mc.player.isInLava())) {
            mc.player.setDeltaMovement(motion.x, 0, motion.z);
        }
    }
}
