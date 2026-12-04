package me.alpha432.oyvey.features.modules.render;

import me.alpha432.oyvey.event.impl.render.Render3DEvent;
import me.alpha432.oyvey.features.modules.Module;
import me.alpha432.oyvey.features.settings.Setting;
import me.alpha432.oyvey.util.render.RenderUtil;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

public class NewChunksModule extends Module {
    private final Setting<Boolean> flowingFluids = bool("FlowingFluids", true);
    private final Setting<Boolean> showExistingFlow = bool("ShowExistingFlow", false);
    private final Setting<Boolean> showUpdates = bool("ShowUpdates", false);
    private final Setting<Boolean> removeOutside = bool("RemoveOutsideRenderDistance", true);
    private final Setting<Integer> distance = num("RenderDistance", 24, 1, 64);
    private final Setting<Integer> height = num("RenderHeight", 64, -64, 320);
    private final Setting<Shape> shape = mode("ShapeMode", Shape.Both);
    private final Setting<Color> newSides = color("NewSides", 80, 235, 120, 35);
    private final Setting<Color> newLines = color("NewLines", 80, 235, 120, 230);
    private final Setting<Color> existingSides = color("ExistingSides", 80, 155, 235, 25);
    private final Setting<Color> existingLines = color("ExistingLines", 80, 155, 235, 210);
    private final Setting<Color> updateSides = color("UpdateSides", 250, 178, 70, 25);
    private final Setting<Color> updateLines = color("UpdateLines", 250, 178, 70, 210);
    private final Setting<Boolean> alarm = bool("Alarm", false);

    private final Map<ChunkPos, Kind> chunks = new HashMap<>();
    private ClientLevel world;
    private int soundCooldown;

    public NewChunksModule() {
        super("NewChunks", "Highlights possibly new chunks and observed updates", Category.RENDER);
    }

    @Override
    public void onDisable() {
        world = null;
        chunks.clear();
    }

    private void updateWorld() {
        if (world == mc.level) return;
        world = mc.level;
        soundCooldown = 0;
        chunks.clear();
    }

    public void onBlockUpdate(BlockPos pos, BlockState state) {
        if (nullCheck()) return;
        updateWorld();
        ChunkPos chunk = new ChunkPos(pos);
        if (chunk.getChessboardDistance(mc.player.chunkPosition()) > distance.getValue()) return;
        if (flowingFluids.getValue() && chunks.get(chunk) != Kind.ExistingFlow && hasNearbySource(pos, state)) {
            if (chunks.put(chunk, Kind.PossiblyNew) != Kind.PossiblyNew && alarm.getValue() && soundCooldown == 0) {
                soundCooldown = 20;
                mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 1.2f);
            }
        } else if (showUpdates.getValue()) {
            chunks.putIfAbsent(chunk, Kind.Updated);
        }
    }

    public void onChunkLoaded(LevelChunk chunk) {
        if (nullCheck() || !flowingFluids.getValue()) return;
        updateWorld();
        ChunkPos pos = chunk.getPos();
        if (pos.getChessboardDistance(mc.player.chunkPosition()) > distance.getValue() || chunks.containsKey(pos)) return;
        for (var section : chunk.getSections()) {
            if (section.hasOnlyAir() || !section.maybeHas(NewChunksModule::isFlowing)) continue;
            boolean[] found = {false};
            section.getStates().count((state, count) -> {
                if (count > 0 && isFlowing(state)) found[0] = true;
            });
            if (found[0]) {
                chunks.put(pos, Kind.ExistingFlow);
                return;
            }
        }
    }

    private static boolean isFlowing(BlockState state) {
        var fluid = state.getFluidState();
        return !fluid.isEmpty() && !fluid.isSource();
    }

    private boolean hasNearbySource(BlockPos pos, BlockState state) {
        if (!isFlowing(state)) return false;
        var fluid = state.getFluidState();
        for (Direction direction : Direction.values()) {
            if (direction == Direction.DOWN) continue;
            var adjacent = mc.level.getFluidState(pos.relative(direction));
            if (adjacent.isSource() && fluid.getType().isSame(adjacent.getType())) return true;
        }
        return false;
    }

    @Override
    public void onTick() {
        updateWorld();
        if (soundCooldown > 0) soundCooldown--;
        if (!nullCheck() && removeOutside.getValue()) {
            ChunkPos player = mc.player.chunkPosition();
            chunks.keySet().removeIf(pos -> pos.getChessboardDistance(player) > distance.getValue());
        }
    }

    @Override
    public void onRender3D(Render3DEvent event) {
        if (nullCheck() || world != mc.level) return;
        ChunkPos player = mc.player.chunkPosition();
        int y = height.getValue();
        chunks.forEach((pos, kind) -> {
            if (pos.getChessboardDistance(player) > distance.getValue() || !mc.level.hasChunk(pos.x, pos.z)) return;
            boolean visible = switch (kind) {
                case PossiblyNew -> flowingFluids.getValue();
                case ExistingFlow -> flowingFluids.getValue() && showExistingFlow.getValue();
                case Updated -> showUpdates.getValue();
            };
            if (!visible) return;
            Color fill = switch (kind) {
                case PossiblyNew -> newSides.getValue();
                case ExistingFlow -> existingSides.getValue();
                case Updated -> updateSides.getValue();
            };
            Color outline = switch (kind) {
                case PossiblyNew -> newLines.getValue();
                case ExistingFlow -> existingLines.getValue();
                case Updated -> updateLines.getValue();
            };
            AABB box = new AABB(pos.getMinBlockX(), y, pos.getMinBlockZ(), pos.getMinBlockX() + 16, y + 0.05, pos.getMinBlockZ() + 16);
            if (shape.getValue() != Shape.Lines) RenderUtil.drawBoxFilled(event.getMatrix(), box, fill);
            if (shape.getValue() != Shape.Sides) RenderUtil.drawBox(event.getMatrix(), box, outline, 1);
        });
    }

    private enum Kind { PossiblyNew, ExistingFlow, Updated }

    public enum Shape { Sides, Lines, Both }
}
