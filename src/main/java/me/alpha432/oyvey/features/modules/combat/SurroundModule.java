/*
 * Adapted from Meteor Client's Surround, Copyright (c) Meteor Development.
 * Modified for OyVey and Minecraft 1.21.11, 2026. GPL-3.0-only.
 */
package me.alpha432.oyvey.features.modules.combat;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.models.Angles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class SurroundModule extends Module {
    private final Setting<Integer> delay = num("Delay", 0, 0, 20);
    private final Setting<Integer> blocksPerTick = num("BlocksPerTick", 1, 1, 8);
    private final Setting<Center> center = mode("Center", Center.Incomplete);
    private final Setting<Boolean> doubleHeight = bool("DoubleHeight", false);
    private final Setting<Boolean> onlyGround = bool("OnlyOnGround", true);
    private final Setting<Boolean> airPlace = bool("AirPlace", true);
    private final Setting<Boolean> rotate = bool("Rotate", true);
    private final Setting<Boolean> swing = bool("Swing", true);
    private final Setting<Boolean> toggleY = bool("ToggleOnYChange", true);
    private final Setting<Boolean> toggleComplete = bool("ToggleOnComplete", false);
    private final Setting<Boolean> toggleDeath = bool("ToggleOnDeath", true);
    private int timer;
    private double startY;
    private boolean initialized;

    public SurroundModule() {
        super("Surround", "Surrounds you with blast-resistant blocks (Meteor, adapted).", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        timer = delay.getValue();
        initialized = !nullCheck();
        if (nullCheck()) return;
        startY = mc.player.getY();
        if (center.getValue() == Center.OnActivate) centerPlayer();
    }

    @Override
    public void onTick() {
        if (nullCheck() || mc.gameMode == null) return;
        if (!initialized) {
            initialized = true;
            startY = mc.player.getY();
            if (center.getValue() == Center.OnActivate) centerPlayer();
        }
        if ((toggleDeath.getValue() && !mc.player.isAlive())
                || (toggleY.getValue() && Math.abs(mc.player.getY() - startY) > 0.1)) {
            disable();
            return;
        }
        if (timer++ < delay.getValue() || (onlyGround.getValue() && !mc.player.onGround())) return;
        timer = 0;
        int slot = findBlock();
        if (slot < 0) return;
        if (center.getValue() == Center.Always) centerPlayer();
        BlockPos origin = mc.player.blockPosition();
        boolean complete = true;
        int placed = 0;
        for (int height = 0; height <= (doubleHeight.getValue() ? 1 : 0); height++) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos pos = origin.relative(direction).above(height);
                if (!mc.level.getBlockState(pos).canBeReplaced()) continue;
                complete = false;
                if (placed < blocksPerTick.getValue() && place(pos, slot)) placed++;
            }
        }
        if (complete && toggleComplete.getValue()) disable();
        else if (!complete && center.getValue() == Center.Incomplete) centerPlayer();
    }

    private int findBlock() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.getItem() instanceof BlockItem item && (item.getBlock() == Blocks.OBSIDIAN
                    || item.getBlock() == Blocks.CRYING_OBSIDIAN || item.getBlock() == Blocks.NETHERITE_BLOCK)) return i;
        }
        return -1;
    }

    private boolean place(BlockPos pos, int slot) {
        if (!mc.level.getEntities(mc.player, new net.minecraft.world.phys.AABB(pos), e -> e.isAlive()).isEmpty()) return false;
        BlockPos clicked = pos;
        Direction face = Direction.UP;
        boolean support = false;
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (!mc.level.getBlockState(neighbor).canBeReplaced()) {
                clicked = neighbor;
                face = direction.getOpposite();
                support = true;
                break;
            }
        }
        if (!support && !airPlace.getValue()) return false;
        Vec3 point = Vec3.atCenterOf(clicked).add(face.getStepX() * .5, face.getStepY() * .5, face.getStepZ() * .5);
        BlockHitResult hit = new BlockHitResult(point, face, clicked, false);
        Runnable action = () -> {
            if (nullCheck() || !isEnabled()) return;
            int previous = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(slot);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            if (swing.getValue()) mc.player.swing(InteractionHand.MAIN_HAND);
            mc.player.getInventory().setSelectedSlot(previous);
        };
        if (rotate.getValue()) OyVey.rotationManager.silent(Angles.pos(point), action);
        else action.run();
        return true;
    }

    private void centerPlayer() {
        BlockPos pos = mc.player.blockPosition();
        mc.player.setPos(pos.getX() + .5, mc.player.getY(), pos.getZ() + .5);
    }

    public enum Center { Never, OnActivate, Incomplete, Always }
}
