package me.alpha432.oyvey.mixin.entity;

import me.alpha432.oyvey.features.modules.player.VelocityModule;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Entity.class)
public class MixinEntity {
    @Redirect(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;push(DDD)V"))
    private void scaleEntityPush(Entity entity, double x, double y, double z) {
        VelocityModule velocity = VelocityModule.activeFor(entity);
        double factor = velocity == null ? 1 : velocity.entityPushFactor();
        if (factor != 0) entity.push(x * factor, y * factor, z * factor);
    }

    @Redirect(method = "updateFluidHeightAndDoFluidPushing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void scaleFluidPush(Entity entity, Vec3 movement) {
        VelocityModule velocity = VelocityModule.activeFor(entity);
        entity.setDeltaMovement(velocity == null ? movement : velocity.liquidMotion(entity.getDeltaMovement(), movement));
    }
}
