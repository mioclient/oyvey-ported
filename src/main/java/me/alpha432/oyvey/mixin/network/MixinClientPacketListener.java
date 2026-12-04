package me.alpha432.oyvey.mixin.network;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.event.impl.network.ChatEvent;
import me.alpha432.oyvey.features.modules.misc.AntiVanishModule;
import me.alpha432.oyvey.features.modules.player.VelocityModule;
import me.alpha432.oyvey.features.modules.render.NewChunksModule;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

import static me.alpha432.oyvey.util.traits.Util.mc;
import static me.alpha432.oyvey.util.traits.Util.EVENT_BUS;

@Mixin(ClientPacketListener.class)
public class MixinClientPacketListener {
    @Redirect(method = "handleSetEntityMotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;lerpMotion(Lnet/minecraft/world/phys/Vec3;)V"))
    private void scaleEntityMotion(Entity entity, Vec3 incoming) {
        VelocityModule velocity = VelocityModule.activeFor(entity);
        entity.lerpMotion(velocity == null ? incoming : velocity.entityMotion(entity.getDeltaMovement(), incoming));
    }

    @Redirect(method = "handleExplosion", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;playerKnockback()Ljava/util/Optional;"))
    private Optional<Vec3> scaleExplosionPush(ClientboundExplodePacket packet) {
        VelocityModule velocity = VelocityModule.activeFor(mc.player);
        return velocity == null ? packet.playerKnockback() : packet.playerKnockback().map(velocity::explosionPush);
    }

    @Inject(method = "handleSystemChat", at = @At("TAIL"))
    private void observeSystemMessage(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        if (packet.overlay() || OyVey.moduleManager == null) return;
        AntiVanishModule module = OyVey.moduleManager.getModuleByClass(AntiVanishModule.class);
        if (module != null && module.isEnabled()) module.onSystemMessage(packet.content());
    }

    @Inject(method = "handleBlockUpdate", at = @At("TAIL"))
    private void observeBlockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        if (OyVey.moduleManager == null) return;
        NewChunksModule module = OyVey.moduleManager.getModuleByClass(NewChunksModule.class);
        if (module != null && module.isEnabled()) module.onBlockUpdate(packet.getPos(), packet.getBlockState());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("TAIL"))
    private void observeSectionUpdates(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        if (OyVey.moduleManager == null) return;
        NewChunksModule module = OyVey.moduleManager.getModuleByClass(NewChunksModule.class);
        if (module != null && module.isEnabled()) packet.runUpdates(module::onBlockUpdate);
    }

    @Inject(method = "handleLevelChunkWithLight", at = @At("TAIL"))
    private void observeChunk(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
        if (OyVey.moduleManager == null || mc.level == null) return;
        NewChunksModule module = OyVey.moduleManager.getModuleByClass(NewChunksModule.class);
        if (module == null || !module.isEnabled()) return;
        var chunk = mc.level.getChunkSource().getChunk(packet.getX(), packet.getZ(), ChunkStatus.FULL, false);
        if (chunk != null) module.onChunkLoaded(chunk);
    }

    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void sendChat(String content, CallbackInfo ci) {
        if (EVENT_BUS.post(new ChatEvent(content))) {
            ci.cancel();
        }
    }
}
