package me.alpha432.oyvey.features.modules.misc;

import me.alpha432.oyvey.OyVey;
import me.alpha432.oyvey.event.impl.network.PacketEvent;
import me.alpha432.oyvey.event.system.Subscribe;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.InteractionUtil;
import me.alpha432.oyvey.util.inventory.InventoryUtil;
import me.alpha432.oyvey.util.inventory.Result;
import me.alpha432.oyvey.util.models.Angles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AutoSignModule extends Module {
    private final Setting<Boolean> autoPlace = bool("AutoPlace", false);
    private final Setting<Integer> placeDelay = num("PlaceDelay", 3, 0, 40);
    private final Setting<Boolean> normalSigns = bool("NormalSigns", true);
    private final Setting<Boolean> hangingSigns = bool("HangingSigns", true);
    private final Setting<Boolean> bothSides = bool("BothSides", false);
    private final Setting<Boolean> separateRear = bool("DifferentRearText", false);
    private final List<Setting<String>> normalFront = template("Front");
    private final List<Setting<String>> normalRear = template("Rear");
    private final List<Setting<String>> hangingFront = template("HangingFront");
    private final List<Setting<String>> hangingRear = template("HangingRear");
    private final Setting<Boolean> signAura = bool("SignAura", false);
    private final Setting<Boolean> rotate = bool("Rotate", true);
    private final Setting<Integer> auraRange = num("SignAuraRange", 4, 1, 6);
    private final Setting<Integer> auraDelay = num("SignAuraDelay", 10, 1, 60);
    private final Setting<Boolean> autoDye = bool("AutoDye", false);
    private final Setting<DyeColor> dyeColor = mode("DyeColor", DyeColor.WHITE);
    private final Setting<Boolean> glow = bool("AutoGlow", false);

    private final Map<BlockPos, Integer> opened = new HashMap<>();
    private final ArrayDeque<Decoration> decorations = new ArrayDeque<>();
    private ClientLevel world;
    private Placement placement;
    private OtherSide otherSide;
    private int tick;
    private int nextAura;
    private boolean interacting;

    public AutoSignModule() {
        super("AutoSign", "Fills normal and hanging signs with configured text", Category.MISC);
    }

    private List<Setting<String>> template(String prefix) {
        return List.of(str(prefix + "1", ""), str(prefix + "2", ""), str(prefix + "3", ""), str(prefix + "4", ""));
    }

    @Override
    public void onDisable() {
        reset(null);
    }

    private void reset(ClientLevel level) {
        world = level;
        opened.clear();
        decorations.clear();
        placement = null;
        otherSide = null;
        tick = nextAura = 0;
        interacting = false;
    }

    public String[] textFor(SignBlockEntity sign, boolean front) {
        if (world != mc.level) reset(mc.level);
        boolean hanging = sign instanceof HangingSignBlockEntity;
        if (!(hanging ? hangingSigns.getValue() : normalSigns.getValue())) return null;
        List<Setting<String>> text = hanging
                ? (front || !separateRear.getValue() ? hangingFront : hangingRear)
                : (front || !separateRear.getValue() ? normalFront : normalRear);
        if (text.stream().allMatch(line -> line.getValue().isBlank())) return null;
        return text.stream().map(Setting::getValue).toArray(String[]::new);
    }

    public void afterEditing(SignBlockEntity sign, boolean front) {
        BlockPos pos = sign.getBlockPos();
        opened.put(pos, tick);
        if (autoDye.getValue() || glow.getValue()) decorations.add(new Decoration(pos, front, tick + 4));
        if (otherSide != null && otherSide.pos().equals(pos) && otherSide.front() == front) {
            otherSide = null;
        } else if (bothSides.getValue()) {
            otherSide = new OtherSide(pos, !front, tick + 200);
        }
    }

    @Subscribe
    private void observePlacement(PacketEvent.Send event) {
        if (!autoPlace.getValue() || interacting || nullCheck() || !mc.isSameThread()) return;
        if (!(event.getPacket() instanceof ServerboundUseItemOnPacket packet)) return;
        if (!(mc.player.getItemInHand(packet.getHand()).getItem() instanceof BlockItem item)
                || item instanceof SignItem) return;
        if (world != mc.level) reset(mc.level);
        BlockHitResult hit = packet.getHitResult();
        BlockPos pos = hit.getBlockPos();
        BlockPos placed = mc.level.getBlockState(pos).canBeReplaced() ? pos : pos.relative(hit.getDirection());
        placement = new Placement(placed, tick + Math.max(1, placeDelay.getValue()), item);
    }

    @Override
    public void onTick() {
        if (world != mc.level) reset(mc.level);
        if (nullCheck() || mc.gameMode == null || mc.screen != null || mc.player.isSpectator()) return;
        tick++;
        if (placement != null && tick >= placement.when()) {
            if (autoPlace.getValue() && mc.level.getBlockState(placement.pos()).is(placement.block().getBlock())) {
                placeSign(placement.pos());
            }
            placement = null;
        }
        while (!decorations.isEmpty() && decorations.peek().when() <= tick) decorate(decorations.remove());
        if (otherSide != null && (!bothSides.getValue() || tick >= otherSide.expires())) otherSide = null;
        if (otherSide != null && mc.level.getBlockEntity(otherSide.pos()) instanceof SignBlockEntity sign
                && sign.isFacingFrontText(mc.player) == otherSide.front() && tick >= nextAura
                && textFor(sign, otherSide.front()) != null) {
            openSign(sign, false);
            nextAura = tick + auraDelay.getValue();
            return;
        }
        if (signAura.getValue() && tick >= nextAura) {
            opened.values().removeIf(seen -> tick - seen > 1200);
            nextAura = tick + auraDelay.getValue();
            tryNearbySign();
        }
    }

    private void placeSign(BlockPos support) {
        Result item = InventoryUtil.find(stack -> stack.getItem() instanceof SignItem
                && (stack.getItem() instanceof HangingSignItem ? hangingSigns.getValue() : normalSigns.getValue()), InventoryUtil.HOTBAR_SCOPE);
        if (!item.found()) return;
        Direction face = item.stack().getItem() instanceof HangingSignItem ? Direction.DOWN : Direction.UP;
        if (mc.level.getBlockState(support.relative(face)).canBeReplaced()) {
            interact(item, InteractionUtil.blockFace(support, face), rotate.getValue());
        }
    }

    private void tryNearbySign() {
        BlockPos pos = mc.player.blockPosition();
        int range = auraRange.getValue();
        SignBlockEntity best = null;
        double closest = range * range;
        for (int x = (pos.getX() - range) >> 4; x <= (pos.getX() + range) >> 4; x++) {
            for (int z = (pos.getZ() - range) >> 4; z <= (pos.getZ() + range) >> 4; z++) {
                var chunk = mc.level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (var entry : chunk.getBlockEntities().entrySet()) {
                    if (!(entry.getValue() instanceof SignBlockEntity sign) || opened.containsKey(entry.getKey())
                            || sign.isWaxed() || textFor(sign, sign.isFacingFrontText(mc.player)) == null) continue;
                    double distance = mc.player.getEyePosition().distanceToSqr(Vec3.atCenterOf(entry.getKey()));
                    if (distance < closest) {
                        closest = distance;
                        best = sign;
                    }
                }
            }
        }
        if (best != null) {
            opened.put(best.getBlockPos(), tick);
            openSign(best, rotate.getValue());
        }
    }

    private boolean openSign(SignBlockEntity sign, boolean rotateToSign) {
        if (sign.isWaxed()) return false;
        BlockHitResult hit = signHit(sign);
        if (!InteractionUtil.canReach(hit.getLocation())) return false;
        if (canEditWith(mc.player.getMainHandItem())) {
            return openSign(hit, rotateToSign, InteractionHand.MAIN_HAND);
        }
        if (canEditWith(mc.player.getOffhandItem())) {
            return openSign(hit, rotateToSign, InteractionHand.OFF_HAND);
        }
        return false;
    }

    private boolean canEditWith(ItemStack stack) {
        return !(stack.getItem() instanceof BlockItem) && !(stack.getItem() instanceof DyeItem)
                && !stack.is(Items.GLOW_INK_SAC) && !stack.is(Items.INK_SAC) && !stack.is(Items.HONEYCOMB);
    }

    private boolean openSign(BlockHitResult hit, boolean rotateToSign, InteractionHand hand) {
        interacting = true;
        try {
            if (rotateToSign) {
                Angles angles = Angles.pos(hit.getLocation());
                OyVey.rotationManager.sendDuplicate(angles.yRot(), angles.xRot());
            }
            return mc.gameMode.useItemOn(mc.player, hand, hit).consumesAction();
        } finally {
            interacting = false;
        }
    }

    private void decorate(Decoration task) {
        if (!(mc.level.getBlockEntity(task.pos()) instanceof SignBlockEntity sign) || sign.isWaxed()
                || sign.isFacingFrontText(mc.player) != task.front()) return;
        BlockHitResult hit = signHit(sign);
        if (autoDye.getValue()) {
            var dye = InventoryUtil.find(stack -> stack.getItem() instanceof DyeItem item && item.getDyeColor() == dyeColor.getValue(),
                    InventoryUtil.FULL_SCOPE);
            interact(dye, hit, rotate.getValue());
        }
        if (glow.getValue()) interact(InventoryUtil.find(Items.GLOW_INK_SAC, InventoryUtil.FULL_SCOPE), hit, rotate.getValue());
    }

    private BlockHitResult signHit(SignBlockEntity sign) {
        var state = sign.getBlockState();
        Direction face = Direction.fromYRot(((SignBlock) state.getBlock()).getYRotationDegrees(state));
        if (!sign.isFacingFrontText(mc.player)) face = face.getOpposite();
        return InteractionUtil.blockFace(sign.getBlockPos(), face);
    }

    private void interact(Result item, BlockHitResult hit, boolean rotateToSign) {
        interacting = true;
        try {
            InteractionUtil.useBlock(item, hit, rotateToSign, true);
        } finally {
            interacting = false;
        }
    }

    private record Placement(BlockPos pos, int when, BlockItem block) {}

    private record OtherSide(BlockPos pos, boolean front, int expires) {}

    private record Decoration(BlockPos pos, boolean front, int when) {}
}
