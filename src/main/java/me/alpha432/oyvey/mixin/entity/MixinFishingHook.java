package me.alpha432.oyvey.mixin.entity;

import me.alpha432.oyvey.features.modules.player.VelocityModule;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FishingHook.class)
public class MixinFishingHook {
    @Inject(method = "pullEntity", at = @At("HEAD"), cancellable = true)
    private void preventFishingPull(Entity entity, CallbackInfo ci) {
        VelocityModule velocity = VelocityModule.activeFor(entity);
        if (velocity != null && velocity.preventsFishingPull()) ci.cancel();
    }
}
