package com.example.multimine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Picks the extra blocks. Used by the server to break them and by the client for the preview. */
public final class Finder {
    public static List<BlockPos> find(Level level, Player player, BlockPos origin, BlockState start, Config config) {
        int max = config.limit() - 1; // the origin counts too
        return config.is(Option.SHAPE, 0)
                ? vein(level, origin, start, config, max)
                : shape(level, player, origin, start, config, max);
    }

    private static boolean breakable(Level level, BlockPos pos, BlockState state) {
        // block entities (chests, furnaces...) are never touched
        return !state.isAir() && !state.hasBlockEntity() && !(state.getBlock() instanceof LiquidBlock)
                && state.getDestroySpeed(level, pos) >= 0;
    }

    private static String kind(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().replace("deepslate_", "");
    }

    private static boolean matches(BlockState start, BlockState state, Config config) {
        if (state.getBlock() == start.getBlock()) return true;
        if (config.is(Option.MATCH, 0)) return false;
        return config.is(Option.MATCH, 2) || kind(start).equals(kind(state));
    }

    private static List<BlockPos> vein(Level level, BlockPos origin, BlockState start, Config config, int max) {
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        boolean tree = config.is(Option.LEAVES, 1) && start.is(BlockTags.LOGS);

        while (!queue.isEmpty() && result.size() < max) {
            BlockPos from = queue.poll();
            for (BlockPos near : BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(1, 1, 1))) {
                if (result.size() >= max) break;
                if (config.is(Option.DIAGONAL, 0) && near.distManhattan(from) != 1) continue;
                BlockPos pos = near.immutable();
                if (!seen.add(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!breakable(level, pos, state)) continue;
                if (matches(start, state, config)) {
                    result.add(pos);
                    queue.add(pos);
                } else if (tree && state.is(BlockTags.LEAVES)
                        && state.hasProperty(BlockStateProperties.PERSISTENT)
                        && !state.getValue(BlockStateProperties.PERSISTENT)) {
                    result.add(pos); // natural leaves only, the search does not spread from them
                }
            }
        }
        return result;
    }

    private static List<BlockPos> shape(Level level, Player player, BlockPos origin, BlockState start,
                                        Config config, int max) {
        int shape = config.get(Option.SHAPE);
        Direction flat = player.getDirection();
        Direction dir = player.getXRot() > 45 ? Direction.DOWN : player.getXRot() < -45 ? Direction.UP : flat;
        List<BlockPos> wanted = new ArrayList<>();

        if (shape == 3 || shape == 4) {
            int r = shape == 3 ? 1 : 2;
            // the wall is perpendicular to the direction the player is looking
            Direction side = dir.getAxis().isVertical() ? flat.getClockWise() : dir.getClockWise();
            Direction up = dir.getAxis().isVertical() ? flat : Direction.UP;
            for (int a = -r; a <= r; a++) {
                for (int b = -r; b <= r; b++) {
                    if (a != 0 || b != 0) wanted.add(origin.relative(side, a).relative(up, b));
                }
            }
        } else {
            for (int i = 0; i < max && wanted.size() < max * 3; i++) {
                if (shape == 5) {
                    BlockPos step = origin.relative(flat, i).below(i);
                    wanted.add(step);
                    wanted.add(step.above());
                    wanted.add(step.above(2));
                } else {
                    BlockPos step = origin.relative(dir, i);
                    wanted.add(step);
                    if (shape == 2) wanted.add(step.below());
                }
            }
        }

        List<BlockPos> result = new ArrayList<>();
        for (BlockPos pos : wanted) {
            if (result.size() >= max) break;
            if (pos.equals(origin)) continue;
            BlockState state = level.getBlockState(pos);
            if (!breakable(level, pos, state)) continue;
            if (config.is(Option.SHAPE_SAME, 1) && !matches(start, state, config)) continue;
            result.add(pos);
        }
        return result;
    }
}
