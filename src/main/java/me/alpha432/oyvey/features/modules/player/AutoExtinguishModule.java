package me.alpha432.oyvey.features.modules.player;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.InteractionUtil;
import me.alpha432.oyvey.util.inventory.InventoryUtil;
import me.alpha432.oyvey.util.inventory.Result;
import me.alpha432.oyvey.util.models.Angles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

public class AutoExtinguishModule extends Module {
    private final Setting<Integer> horizontal = num("HorizontalRadius", 4, 0, 6);
    private final Setting<Integer> vertical = num("VerticalRadius", 4, 0, 6);
    private final Setting<Integer> limit = num("BlocksPerTick", 5, 1, 50);
    private final Setting<Boolean> water = bool("Water", false);
    private final Setting<Boolean> center = bool("Center", false);
    private final Setting<Boolean> onGround = bool("OnGround", false);

    private ClientLevel world;
    private BlockPos waterPos;
    private int waterTicks;

    public AutoExtinguishModule() {
        super("AutoExtinguish", "Puts out nearby fires or uses a water bucket to extinguish you", Category.PLAYER);
    }

    @Override
    public void onDisable() {
        world = null;
        waterPos = null;
    }

    @Override
    public void onTick() {
        if (world != mc.level) {
            world = mc.level;
            waterPos = null;
        }
        if (nullCheck() || mc.gameMode == null || mc.screen != null || mc.player.isSpectator()) return;
        if (waterPos != null) {
            recoverWater();
            return;
        }
        if (onGround.getValue() && !mc.player.onGround()) return;
        BlockPos feet = mc.player.blockPosition();
        if (water.getValue() && !mc.level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, feet)
                && mc.player.isOnFire() && !mc.player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            placeWater(feet);
        }
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-horizontal.getValue(), -vertical.getValue(), -horizontal.getValue()),
                feet.offset(horizontal.getValue(), vertical.getValue(), horizontal.getValue()))) {
            if (putOut(pos) && ++count >= limit.getValue()) break;
        }
    }

    private boolean putOut(BlockPos pos) {
        return mc.level.getBlockState(pos).getBlock() instanceof BaseFireBlock
                && InteractionUtil.canReach(Vec3.atCenterOf(pos))
                && mc.gameMode.startDestroyBlock(pos.immutable(), Direction.UP);
    }

    private void placeWater(BlockPos feet) {
        if (!mc.level.getFluidState(feet).isEmpty()) return;
        Result bucket = InventoryUtil.find(Items.WATER_BUCKET, InventoryUtil.HOTBAR_SCOPE);
        if (!bucket.found()) return;
        putOut(feet);
        if (center.getValue()) mc.player.setPos(feet.getX() + 0.5, mc.player.getY(), feet.getZ() + 0.5);
        if (useBucket(bucket, Vec3.atBottomCenterOf(feet))) {
            waterPos = feet;
            waterTicks = 0;
        }
    }

    private void recoverWater() {
        if (++waterTicks > 40 || !InteractionUtil.canReach(Vec3.atCenterOf(waterPos))) {
            waterPos = null;
            return;
        }
        if (mc.level.getFluidState(waterPos).is(Fluids.WATER) && mc.level.getFluidState(waterPos).isSource()
                && (waterTicks >= 5 || !mc.player.isOnFire())) {
            Result bucket = InventoryUtil.find(Items.BUCKET, InventoryUtil.HOTBAR_SCOPE);
            if (bucket.found() && useBucket(bucket, Vec3.atCenterOf(waterPos))) waterPos = null;
        }
    }

    private boolean useBucket(Result bucket, Vec3 target) {
        int selected = InventoryUtil.selected();
        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        Angles aim = Angles.pos(target);
        if (!InventoryUtil.swap(bucket)) return false;
        try {
            mc.player.setYRot(aim.yRot());
            mc.player.setXRot(aim.xRot());
            OyVey.rotationManager.sendDuplicate(aim.yRot(), aim.xRot());
            return mc.gameMode.useItem(mc.player, bucket.hand()).consumesAction();
        } finally {
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            InventoryUtil.swapBack(bucket, selected);
        }
    }
}
