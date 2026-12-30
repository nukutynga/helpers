package com.example.bridge;

import com.example.helpers.Settings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Places a block one step ahead of the block you stand on, without sneaking over the edge. */
public class Bridge implements ClientModInitializer {
    private int wait;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (wait > 0) wait--;
            else if (Settings.BRIDGE.on() && client.options.keyUse.isDown() && place(client)) wait = 4;
        });
    }

    private static boolean place(Minecraft client) {
        var player = client.player;
        if (player == null || client.level == null || client.gameMode == null) return false;
        if (player.isSpectator() || player.getXRot() < Settings.BRIDGE_ANGLE.number()) return false;
        InteractionHand hand = player.getMainHandItem().getItem() instanceof BlockItem ? InteractionHand.MAIN_HAND
                : player.getOffhandItem().getItem() instanceof BlockItem ? InteractionHand.OFF_HAND : null;
        if (hand == null) return false;

        BlockPos support = player.blockPosition().below();
        if (client.level.getBlockState(support).canBeReplaced()) return false;
        // only when the crosshair points at nothing or at the top of the block under the feet
        HitResult look = client.hitResult;
        boolean atNothing = look == null || look.getType() == HitResult.Type.MISS;
        boolean atSupport = look instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(support) && hit.getDirection() == Direction.UP;
        if (!atNothing && !atSupport) return false;

        Direction ahead = player.getDirection();
        if (!client.level.getBlockState(support.relative(ahead)).canBeReplaced()) return false;
        Vec3 face = new Vec3(support.getX() + 0.5 + ahead.getStepX() * 0.5, support.getY() + 0.5,
                support.getZ() + 0.5 + ahead.getStepZ() * 0.5);
        var result = client.gameMode.useItemOn(player, hand, new BlockHitResult(face, ahead, support, false));
        if (result.consumesAction()) player.swing(hand);
        return true;
    }
}
