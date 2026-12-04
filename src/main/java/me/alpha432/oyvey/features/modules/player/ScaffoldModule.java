package me.alpha432.oyvey.features.modules.player;

import me.alpha432.oyvey.event.impl.render.Render3DEvent;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.InteractionUtil;
import me.alpha432.oyvey.util.inventory.InventoryUtil;
import me.alpha432.oyvey.util.inventory.Result;
import me.alpha432.oyvey.util.inventory.ResultType;
import me.alpha432.oyvey.util.render.RenderUtil;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class ScaffoldModule extends Module {
    private final Setting<String> blocks = str("Blocks", "");
    private final Setting<ListMode> blockFilter = mode("BlocksFilter", ListMode.Blacklist);
    private final Setting<Boolean> fastTower = bool("FastTower", false);
    private final Setting<Double> towerSpeed = num("TowerSpeed", 0.5, 0.0, 1.0);
    private final Setting<Boolean> whileMoving = bool("WhileMoving", false);
    private final Setting<Boolean> onlyOnClick = bool("OnlyOnClick", false);
    private final Setting<Boolean> swing = bool("Swing", false);
    private final Setting<Boolean> autoSwitch = bool("AutoSwitch", true);
    private final Setting<Boolean> rotate = bool("Rotate", true);
    private final Setting<Boolean> airPlace = bool("AirPlace", false);
    private final Setting<Double> ahead = num("AheadDistance", 0.0, 0.0, 1.0);
    private final Setting<Integer> fallbackRange = num("ClosestBlockRange", 4, 0, 8);
    private final Setting<Double> radius = num("Radius", 0.0, 0.0, 6.0);
    private final Setting<Integer> blocksPerTick = num("BlocksPerTick", 3, 1, 16);
    private final Setting<Boolean> render = bool("Render", true);
    private final Setting<Shape> shape = mode("ShapeMode", Shape.Both);
    private final Setting<Color> sides = color("SideColor", 197, 137, 232, 10);
    private final Setting<Color> lines = color("LineColor", 197, 137, 232, 255);

    private final Map<BlockPos, Integer> highlights = new HashMap<>();
    private ClientLevel world;
    private int tick;

    public ScaffoldModule() {
        super("Scaffold", "Places blocks underneath you while moving or towering", Category.PLAYER);
    }

    @Override
    public void onDisable() {
        world = null;
        highlights.clear();
    }

    @Override
    public void onTick() {
        if (world != mc.level) {
            world = mc.level;
            highlights.clear();
        }
        tick++;
        highlights.values().removeIf(until -> until <= tick);
        updateScaffold();
    }

    private void updateScaffold() {
        if (nullCheck() || mc.gameMode == null || mc.screen != null || mc.player.isSpectator()
                || onlyOnClick.getValue() && !mc.options.keyUse.isDown()) return;

        Set<String> selectedBlocks = Arrays.stream(blocks.getValue().split(","))
                .map(String::strip)
                .filter(id -> !id.isEmpty())
                .map(id -> id.contains(":") ? id : "minecraft:" + id)
                .collect(Collectors.toSet());
        Vec3 motion = mc.player.getDeltaMovement();
        boolean tower = fastTower.getValue() && mc.options.keyJump.isDown() && !mc.options.keyShift.isDown()
                && (whileMoving.getValue() || mc.player.input.getMoveVector().lengthSquared() < 0.001f);
        Vec3 target = mc.player.position().add(tower ? 0 : motion.x * ahead.getValue(), -0.75 + Math.min(0, motion.y),
                tower ? 0 : motion.z * ahead.getValue());
        if (mc.options.keyShift.isDown() && !mc.options.keyJump.isDown()) target = target.add(0, -1, 0);
        BlockPos center = BlockPos.containing(target);

        if (airPlace.getValue()) {
            placeArea(center, selectedBlocks);
        } else if (!place(center, selectedBlocks, false) && InteractionUtil.calcSide(center) == null) {
            int range = fallbackRange.getValue();
            var candidates = new ArrayList<BlockPos>();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, -range, -range), center.offset(range, 0, range))) {
                if (mc.level.getBlockState(pos).canBeReplaced() && InteractionUtil.calcSide(pos) != null
                        && InteractionUtil.canReach(Vec3.atCenterOf(pos))) candidates.add(pos.immutable());
            }
            candidates.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
            for (BlockPos pos : candidates) {
                if (place(pos, selectedBlocks, false)) break;
            }
        }

        if (tower && findBlock(center, selectedBlocks).found() && mc.level.noCollision(mc.player, mc.player.getBoundingBox().move(0, 1, 0))) {
            mc.player.setDeltaMovement(motion.x, towerSpeed.getValue(), motion.z);
        }
    }

    private void placeArea(BlockPos center, Set<String> selectedBlocks) {
        int range = (int) Math.ceil(radius.getValue());
        var candidates = new ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, 0, -range), center.offset(range, 0, range))) {
            if (pos.distSqr(center) <= radius.getValue() * radius.getValue()) candidates.add(pos.immutable());
        }
        candidates.sort(Comparator.comparingDouble(pos -> pos.distSqr(center)));
        int placed = 0;
        for (BlockPos pos : candidates) {
            if (place(pos, selectedBlocks, true) && ++placed >= blocksPerTick.getValue()) break;
        }
    }

    private boolean place(BlockPos pos, Set<String> selectedBlocks, boolean air) {
        if (!InteractionUtil.isPlaceable(pos, true)) return false;
        Result item = findBlock(pos, selectedBlocks);
        if (!InteractionUtil.useBlock(item, InteractionUtil.placementHit(pos, air), rotate.getValue(), swing.getValue())) return false;
        if (render.getValue()) highlights.put(pos.immutable(), tick + 8);
        return true;
    }

    private Result findBlock(BlockPos pos, Set<String> selectedBlocks) {
        return InventoryUtil.find((stack, scope) -> InventoryUtil.HOTBAR_SCOPE.contains(scope)
                && (autoSwitch.getValue() || scope == ResultType.OFFHAND || stack == mc.player.getMainHandItem())
                && validBlock(stack, pos, selectedBlocks));
    }

    private boolean validBlock(ItemStack stack, BlockPos pos, Set<String> selectedBlocks) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) return false;
        var block = item.getBlock();
        boolean selected = selectedBlocks.contains(BuiltInRegistries.BLOCK.getKey(block).toString());
        return selected == (blockFilter.getValue() == ListMode.Whitelist)
                && block.defaultBlockState().isCollisionShapeFullBlock(mc.level, pos)
                && (!(block instanceof FallingBlock) || !FallingBlock.isFree(mc.level.getBlockState(pos.below())));
    }

    @Override
    public void onRender3D(Render3DEvent event) {
        if (!render.getValue() || world != mc.level) return;
        for (BlockPos pos : highlights.keySet()) {
            if (shape.getValue() != Shape.Lines) RenderUtil.drawBoxFilled(event.getMatrix(), pos, sides.getValue());
            if (shape.getValue() != Shape.Sides) RenderUtil.drawBox(event.getMatrix(), pos, lines.getValue(), 1);
        }
    }

    public enum ListMode { Whitelist, Blacklist }

    public enum Shape { Sides, Lines, Both }
}
