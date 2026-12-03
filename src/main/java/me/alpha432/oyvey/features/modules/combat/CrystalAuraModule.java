/*
 * Adapted from Meteor Client's CrystalAura and DamageUtils,
 * Copyright (c) Meteor Development. Modified for OyVey and Minecraft
 * 1.21.11, 2026. GPL-3.0-only.
 */
package me.alpha432.oyvey.features.modules.combat;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.models.Angles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class CrystalAuraModule extends Module {
    private final Setting<Float> targetRange = num("TargetRange", 10f, 1f, 16f);
    private final Setting<Float> minDamage = num("MinDamage", 6f, 0f, 36f);
    private final Setting<Float> maxDamage = num("MaxSelfDamage", 6f, 0f, 84f);
    private final Setting<Boolean> antiSuicide = bool("AntiSuicide", true);
    private final Setting<Boolean> rotate = bool("Rotate", true);
    private final Setting<Boolean> autoSwitch = bool("AutoSwitch", true);
    private final Setting<Boolean> swapBack = bool("SwapBack", true);
    private final Setting<Boolean> place = bool("Place", true);
    private final Setting<Integer> placeDelay = num("PlaceDelay", 0, 0, 20);
    private final Setting<Float> placeRange = num("PlaceRange", 4.5f, 1f, 6f);
    private final Setting<Boolean> oldPlacement = bool("1.12Placement", false);
    private final Setting<Boolean> breakCrystals = bool("Break", true);
    private final Setting<Integer> breakDelay = num("BreakDelay", 0, 0, 20);
    private final Setting<Float> breakRange = num("BreakRange", 4.5f, 1f, 6f);
    private final Setting<Integer> ticksExisted = num("TicksExisted", 0, 0, 20);
    private final Setting<Boolean> pauseUse = bool("PauseOnUse", true);
    private final Setting<Boolean> pauseLag = bool("PauseOnLag", true);
    private final Setting<Float> pauseHealth = num("PauseHealth", 5f, 0f, 36f);
    private final Setting<Boolean> facePlace = bool("FacePlace", true);
    private final Setting<Float> faceHealth = num("FacePlaceHealth", 8f, 0f, 36f);
    private int placeTimer, breakTimer;

    public CrystalAuraModule() {
        super("CrystalAura", "Places and breaks crystals near enemies (Meteor, conservative damage estimate).", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        placeTimer = 0;
        breakTimer = 0;
    }

    @Override
    public void onTick() {
        if (nullCheck() || mc.gameMode == null || !mc.player.isAlive()
                || (pauseUse.getValue() && mc.player.isUsingItem())
                || (pauseLag.getValue() && OyVey.serverManager.isServerNotResponding())
                || mc.player.getHealth() + mc.player.getAbsorptionAmount() <= pauseHealth.getValue()) return;
        Player target = null;
        double closest = targetRange.getValue() * targetRange.getValue();
        for (Player player : mc.level.players()) {
            double distance = player.distanceToSqr(mc.player);
            if (player == mc.player || !player.isAlive() || player.isCreative() || player.isSpectator()
                    || OyVey.friendManager.isFriend(player) || distance > closest) continue;
            target = player;
            closest = distance;
        }
        if (target == null) return;
        if (placeTimer > 0) placeTimer--;
        if (breakTimer > 0) breakTimer--;
        if (breakCrystals.getValue() && breakTimer == 0) {
            EndCrystal best = null;
            double damage = 0;
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof EndCrystal crystal) || !crystal.isAlive()
                        || crystal.tickCount < ticksExisted.getValue()
                        || mc.player.distanceTo(crystal) > breakRange.getValue()) continue;
                double candidate = targetDamage(target, crystal.position());
                if (candidate < minimum(target) || candidate <= damage || !safe(crystal.position())) continue;
                best = crystal;
                damage = candidate;
            }
            if (best != null) {
                EndCrystal crystal = best;
                Runnable attack = () -> {
                    if (nullCheck() || !isEnabled() || !crystal.isAlive()) return;
                    mc.gameMode.attack(mc.player, crystal);
                    mc.player.swing(InteractionHand.MAIN_HAND);
                };
                if (rotate.getValue()) OyVey.rotationManager.silent(Angles.entity(crystal), attack);
                else attack.run();
                breakTimer = breakDelay.getValue() + 1;
            }
        }
        if (!place.getValue() || placeTimer > 0) return;
        InteractionHand hand = mc.player.getOffhandItem().is(Items.END_CRYSTAL) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        int slot = findCrystal();
        if (hand == InteractionHand.MAIN_HAND && slot < 0) return;
        BlockPos bestPos = null;
        double bestDamage = 0;
        int radius = (int) Math.ceil(placeRange.getValue());
        BlockPos origin = mc.player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            var state = mc.level.getBlockState(pos);
            if (!state.is(Blocks.OBSIDIAN) && !state.is(Blocks.BEDROCK)) continue;
            Vec3 hit = Vec3.atCenterOf(pos).add(0, .5, 0);
            if (mc.player.getEyePosition().distanceTo(hit) > placeRange.getValue()) continue;
            if (!mc.level.getBlockState(pos.above()).isAir()
                    || (oldPlacement.getValue() && !mc.level.getBlockState(pos.above(2)).isAir())) continue;
            if (!mc.level.getEntities((Entity) null, new AABB(pos.above()).expandTowards(0, 1, 0), e -> e.isAlive()).isEmpty()) continue;
            Vec3 explosion = Vec3.atBottomCenterOf(pos.above());
            double damage = targetDamage(target, explosion);
            if (damage < minimum(target) || damage <= bestDamage || !safe(explosion)) continue;
            bestPos = pos.immutable();
            bestDamage = damage;
        }
        if (bestPos == null) return;
        BlockPos position = bestPos;
        Vec3 point = Vec3.atCenterOf(position).add(0, .5, 0);
        Runnable action = () -> {
            if (nullCheck() || !isEnabled()) return;
            int previous = mc.player.getInventory().getSelectedSlot();
            if (hand == InteractionHand.MAIN_HAND) mc.player.getInventory().setSelectedSlot(slot);
            mc.gameMode.useItemOn(mc.player, hand, new BlockHitResult(point, Direction.UP, position, false));
            mc.player.swing(hand);
            if (swapBack.getValue()) mc.player.getInventory().setSelectedSlot(previous);
        };
        if (rotate.getValue()) OyVey.rotationManager.silent(Angles.pos(point), action);
        else action.run();
        placeTimer = placeDelay.getValue() + 1;
    }

    private int findCrystal() {
        int current = mc.player.getInventory().getSelectedSlot();
        if (mc.player.getMainHandItem().is(Items.END_CRYSTAL)) return current;
        if (autoSwitch.getValue()) {
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(Items.END_CRYSTAL)) return i;
        }
        return -1;
    }

    private double minimum(Player target) {
        return facePlace.getValue() && target.getHealth() + target.getAbsorptionAmount() <= faceHealth.getValue()
                ? 1 : minDamage.getValue();
    }

    private boolean safe(Vec3 explosion) {
        // Use unreduced damage as a deliberately conservative upper bound: armour,
        // resistance and enchantments can change between the decision and explosion.
        double damage = rawDamage(mc.player, explosion);
        return damage <= maxDamage.getValue()
                && (!antiSuicide.getValue() || damage < mc.player.getHealth() + mc.player.getAbsorptionAmount());
    }

    private double targetDamage(LivingEntity target, Vec3 explosion) {
        // Raw damage is only an upper-bound estimate; armour and effects reduce it.
        return rawDamage(target, explosion);
    }

    private double rawDamage(LivingEntity target, Vec3 explosion) {
        double distance = target.position().distanceTo(explosion) / 12;
        if (distance > 1) return 0;
        double exposure = ServerExplosion.getSeenPercent(explosion, target);
        double impact = (1 - distance) * exposure;
        double raw = Math.floor((impact * impact + impact) * 42 + 1);
        return switch (mc.level.getDifficulty()) {
            case PEACEFUL -> 0;
            case EASY -> Math.min(raw / 2 + 1, raw);
            case HARD -> raw * 1.5;
            default -> raw;
        };
    }
}
