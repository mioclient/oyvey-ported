package me.alpha432.oyvey.features.modules.misc;

import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.InteractionUtil;
import me.alpha432.oyvey.util.inventory.InventoryUtil;
import me.alpha432.oyvey.util.inventory.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;

public class TreeAuraModule extends Module {
    private final Setting<Boolean> rotate = bool("Rotate", false);
    private final Setting<Integer> plantDelay = num("PlantDelay", 6, 0, 25);
    private final Setting<Integer> bonemealDelay = num("BonemealDelay", 3, 0, 25);
    private final Setting<Integer> radius = num("Radius", 4, 1, 5);
    private final Setting<Integer> vertical = num("YRange", 3, 1, 5);
    private final Setting<SortMode> sort = mode("SortMode", SortMode.Farthest);

    private int plantTicks;
    private int bonemealTicks;

    public TreeAuraModule() {
        super("TreeAura", "Plants and fertilizes nearby saplings", Category.MISC);
    }

    @Override
    public void onEnable() {
        plantTicks = bonemealTicks = 0;
    }

    @Override
    public void onTick() {
        if (nullCheck() || mc.gameMode == null || mc.screen != null || mc.player.isSpectator()) return;
        if (plantTicks > 0) plantTicks--;
        if (bonemealTicks > 0) bonemealTicks--;
        if (plantTicks == 0) {
            Result sapling = InventoryUtil.find(stack -> Block.byItem(stack.getItem()) instanceof SaplingBlock, InventoryUtil.HOTBAR_SCOPE);
            if (sapling.found() && act(sapling, this::canPlant)) plantTicks = Math.max(1, plantDelay.getValue());
        }
        if (bonemealTicks == 0) {
            Result bonemeal = InventoryUtil.find(Items.BONE_MEAL, InventoryUtil.HOTBAR_SCOPE);
            if (bonemeal.found() && act(bonemeal, pos -> mc.level.getBlockState(pos).getBlock() instanceof SaplingBlock)) {
                bonemealTicks = Math.max(1, bonemealDelay.getValue());
            }
        }
    }

    private boolean act(Result item, Predicate<BlockPos> target) {
        BlockPos center = mc.player.blockPosition();
        int r = radius.getValue();
        int y = vertical.getValue();
        var positions = BlockPos.betweenClosed(center.offset(-r, -y, -r), center.offset(r, y, r));
        Comparator<BlockPos> nearest = Comparator.comparingDouble(pos -> mc.player.distanceToSqr(Vec3.atCenterOf(pos)));
        if (sort.getValue() == SortMode.Farthest) nearest = nearest.reversed();
        return StreamSupport.stream(positions.spliterator(), false)
                .filter(pos -> Math.hypot(pos.getX() - center.getX(), pos.getZ() - center.getZ()) <= r)
                .filter(pos -> InteractionUtil.canReach(InteractionUtil.blockFace(pos, Direction.UP).getLocation()))
                .filter(target)
                .map(BlockPos::immutable)
                .min(nearest)
                .map(pos -> InteractionUtil.useBlock(item, InteractionUtil.blockFace(pos, Direction.UP), rotate.getValue(), true))
                .orElse(false);
    }

    private boolean canPlant(BlockPos pos) {
        if (!mc.level.getBlockState(pos).is(BlockTags.DIRT)) return false;
        for (int height = 1; height <= 5; height++) {
            BlockPos above = pos.above(height);
            if (!mc.level.getBlockState(above).isAir()) return false;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (!mc.level.getBlockState(above.relative(direction, height)).isAir()) return false;
            }
        }
        return true;
    }

    public enum SortMode { Closest, Farthest }
}
