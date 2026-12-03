package me.alpha432.oyvey.mixin.world;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.features.modules.movement.JesusModule;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlock.class)
public class MixinLiquidBlock {
    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
    private void oyvey$solidLiquid(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
                                   CallbackInfoReturnable<VoxelShape> cir) {
        if (OyVey.moduleManager == null || !(context instanceof EntityCollisionContext entityContext)
                || entityContext.getEntity() != net.minecraft.client.Minecraft.getInstance().player) return;
        JesusModule module = OyVey.moduleManager.getModuleByClass(JesusModule.class);
        if (module != null && module.solid(state, pos)) cir.setReturnValue(Shapes.block());
    }
}
