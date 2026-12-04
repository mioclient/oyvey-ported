package me.alpha432.oyvey.features.modules.misc;

import me.alpha432.oyvey.event.impl.render.Render3DEvent;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.InteractionUtil;
import me.alpha432.oyvey.util.inventory.InventoryUtil;
import me.alpha432.oyvey.util.inventory.Result;
import me.alpha432.oyvey.util.render.RenderUtil;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class AutoWitherModule extends Module {
    private final Setting<Integer> horizontal = num("HorizontalRadius", 4, 1, 6);
    private final Setting<Integer> vertical = num("VerticalRadius", 3, 1, 6);
    private final Setting<Priority> priority = mode("Priority", Priority.Closest);
    private final Setting<Integer> witherDelay = num("WitherDelay", 20, 0, 100);
    private final Setting<Integer> blockDelay = num("BlockDelay", 1, 0, 20);
    private final Setting<Boolean> rotate = bool("Rotate", true);
    private final Setting<Boolean> turnOff = bool("TurnOff", false);
    private final Setting<Shape> shape = mode("ShapeMode", Shape.Both);
    private final Setting<Color> sides = color("SideColor", 197, 137, 232, 30);
    private final Setting<Color> lines = color("LineColor", 197, 137, 232, 255);

    private ClientLevel world;
    private List<BlockPos> build = List.of();
    private int stage;
    private int cooldown;
    private int retries;

    public AutoWitherModule() {
        super("AutoWither", "Builds a wither from soul blocks and wither skeleton skulls", Category.MISC);
    }

    @Override
    public void onDisable() {
        world = null;
        build = List.of();
    }

    @Override
    public void onTick() {
        if (world != mc.level) {
            world = mc.level;
            build = List.of();
            cooldown = 0;
        }
        if (nullCheck() || mc.gameMode == null || mc.screen != null || mc.player.isSpectator()
                || mc.level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (build.isEmpty()) {
            if (!mc.player.isCreative() && (count(false) < 4 || count(true) < 3)) {
                mc.player.displayClientMessage(Component.literal("AutoWither: put four soul blocks and three skulls in your hotbar or offhand."), false);
                disable();
                return;
            }
            build = findSite();
            stage = retries = 0;
            if (build.isEmpty()) {
                cooldown = 5;
                return;
            }
        }

        do {
            boolean skull = stage >= 4;
            BlockPos pos = build.get(stage);
            Result item = InventoryUtil.find(stack -> skull ? stack.is(Items.WITHER_SKELETON_SKULL)
                    : stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL), InventoryUtil.HOTBAR_SCOPE);
            if (!item.found() || !InteractionUtil.isPlaceable(pos, true)
                    || !InteractionUtil.useBlock(item, InteractionUtil.placementHit(pos, false), rotate.getValue(), true)) {
                if (++retries >= 5) finish(false);
                else cooldown = 2;
                return;
            }
            retries = 0;
            if (++stage == build.size()) {
                finish(true);
                return;
            }
        } while (blockDelay.getValue() == 0);
        cooldown = Math.max(0, blockDelay.getValue() - 1);
    }

    private int count(boolean skull) {
        int count = 0;
        for (int slot = 0; slot <= 9; slot++) {
            var stack = slot == 9 ? mc.player.getOffhandItem() : mc.player.getInventory().getItem(slot);
            if (skull ? stack.is(Items.WITHER_SKELETON_SKULL) : stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private List<BlockPos> findSite() {
        BlockPos player = mc.player.blockPosition();
        int r = horizontal.getValue();
        int y = vertical.getValue();
        var sites = new ArrayList<List<BlockPos>>();
        for (BlockPos pos : BlockPos.betweenClosed(player.offset(-r, -y, -r), player.offset(r, y, r))) {
            if (!mc.level.getBlockState(pos.below()).isFaceSturdy(mc.level, pos.below(), Direction.UP)
                    || !InteractionUtil.canReach(Vec3.atCenterOf(pos.above()))) continue;
            addSite(sites, pos.immutable(), Direction.EAST);
            addSite(sites, pos.immutable(), Direction.SOUTH);
        }
        if (sites.isEmpty()) return List.of();
        if (priority.getValue() == Priority.Random) return sites.get(ThreadLocalRandom.current().nextInt(sites.size()));
        Comparator<List<BlockPos>> distance = Comparator.comparingDouble(site -> mc.player.distanceToSqr(Vec3.atCenterOf(site.getFirst())));
        if (priority.getValue() == Priority.Furthest) distance = distance.reversed();
        return sites.stream().min(distance).orElseThrow();
    }

    private void addSite(List<List<BlockPos>> sites, BlockPos foot, Direction axis) {
        if (!mc.level.getBlockState(foot.relative(axis)).isAir()
                || !mc.level.getBlockState(foot.relative(axis.getOpposite())).isAir()) return;
        BlockPos middle = foot.above();
        BlockPos left = middle.relative(axis);
        BlockPos right = middle.relative(axis.getOpposite());
        List<BlockPos> positions = List.of(foot, middle, left, right, middle.above(), left.above(), right.above());
        for (BlockPos pos : positions) {
            if (mc.level.isOutsideBuildHeight(pos) || !InteractionUtil.isPlaceable(pos, true)
                    || !mc.level.isUnobstructed(Blocks.STONE.defaultBlockState(), pos,
                    CollisionContext.empty())) return;
        }
        sites.add(positions);
    }

    private void finish(boolean completed) {
        build = List.of();
        cooldown = Math.max(completed ? 0 : 5, witherDelay.getValue());
        if (completed && turnOff.getValue()) disable();
    }

    @Override
    public void onRender3D(Render3DEvent event) {
        if (world != mc.level) return;
        for (int i = 0; i < build.size(); i++) {
            BlockPos p = build.get(i);
            AABB box = i < 4 ? new AABB(p) : new AABB(p.getX() + 0.25, p.getY(), p.getZ() + 0.25,
                    p.getX() + 0.75, p.getY() + 0.5, p.getZ() + 0.75);
            if (shape.getValue() != Shape.Lines) RenderUtil.drawBoxFilled(event.getMatrix(), box, sides.getValue());
            if (shape.getValue() != Shape.Sides) RenderUtil.drawBox(event.getMatrix(), box, lines.getValue(), 1);
        }
    }

    public enum Priority { Closest, Furthest, Random }

    public enum Shape { Sides, Lines, Both }
}
