package com.example.multimine;

import com.example.helpers.Settings;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MultiMine implements ModInitializer {
    private final Map<UUID, Config> active = new HashMap<>();
    private boolean busy;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(Sync.TYPE, Sync.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Sync.TYPE, (sync, context) -> {
            UUID id = context.player().getUUID();
            if (sync.active()) active.put(id, sync.config());
            else active.remove(id);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> active.remove(handler.getPlayer().getUUID()));

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (busy || !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel world)) return;
            Config config = active.get(player.getUUID());
            if (config == null || !Settings.MULTI.on()) return;
            busy = true; // destroyBlock fires this event again
            try {
                mine(world, serverPlayer, pos, state, config);
            } finally {
                busy = false;
            }
        });
    }

    private static void mine(ServerLevel level, ServerPlayer player, BlockPos origin, BlockState start, Config config) {
        boolean creative = player.isCreative();
        Item tool = player.getMainHandItem().getItem();
        int reserve = new int[]{0, 1, 10, 25}[config.get(Option.RESERVE)];
        int minFood = new int[]{0, 3, 6}[config.get(Option.HUNGER)];
        boolean collect = config.is(Option.DROPS, 1) && !creative;

        if (!creative && !allowed(player, start, config)) return;
        if (collect) collect(level, player, origin);

        for (BlockPos pos : Finder.find(level, player, origin, start, config)) {
            BlockState state = level.getBlockState(pos);
            if (!creative) {
                ItemStack held = player.getMainHandItem();
                if (held.getItem() != tool) break; // the tool broke
                if (reserve > 0 && held.isDamageableItem()
                        && held.getMaxDamage() - held.getDamageValue() <= reserve) break;
                if (minFood > 0 && player.getFoodData().getFoodLevel() <= minFood) break;
                if (!allowed(player, state, config)) continue;
            }
            if (player.gameMode.destroyBlock(pos)) {
                if (!creative && config.is(Option.EXHAUST, 1)) player.causeFoodExhaustion(0.1f);
                if (collect) collect(level, player, pos);
            }
        }
    }

    private static boolean allowed(ServerPlayer player, BlockState state, Config config) {
        return config.is(Option.TOOL, 0) || !state.requiresCorrectToolForDrops()
                || player.hasCorrectToolForDrops(state);
    }

    /** Moves freshly dropped items to the player. */
    private static void collect(ServerLevel level, ServerPlayer player, BlockPos pos) {
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos), e -> e.getAge() == 0)) {
            drop.setPos(player.getX(), player.getY(), player.getZ());
        }
    }
}
