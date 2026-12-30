package com.example.harvest;

import com.example.helpers.Settings;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

/**
 * Right click on a ripe crop harvests and replants it. While the button is held the game repeats
 * the click every few ticks, which is the cooldown between crops.
 */
public class SmartHarvest implements ModInitializer {
    @Override
    public void onInitialize() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !Settings.HARVEST.on()) return InteractionResult.PASS;
            if (player.isShiftKeyDown() || player.isSpectator() || !player.mayBuild()) return InteractionResult.PASS;
            if (Settings.HARVEST_HOE.on() && !player.getMainHandItem().is(ItemTags.HOES)) return InteractionResult.PASS;
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            BlockState young = replanted(state);
            if (young == null) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) harvest(server, player, pos, state, young);
            // SUCCESS stops the held item from being used on the crop
            return InteractionResult.SUCCESS;
        });
    }

    /** The freshly planted form of a ripe crop, or null if this is not a ripe crop. */
    private static BlockState replanted(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CropBlock crop) return crop.isMaxAge(state) ? crop.getStateForAge(0) : null;
        if (block instanceof NetherWartBlock) {
            return state.getValue(BlockStateProperties.AGE_3) == 3 ? state.setValue(BlockStateProperties.AGE_3, 0) : null;
        }
        if (block instanceof CocoaBlock) {
            return state.getValue(BlockStateProperties.AGE_2) == 2 ? state.setValue(BlockStateProperties.AGE_2, 0) : null;
        }
        return null;
    }

    private static void harvest(ServerLevel level, Player player, BlockPos pos, BlockState state, BlockState young) {
        // protection mods may forbid breaking here
        if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, null)) return;
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, player.getMainHandItem());

        // the seed is whatever places this crop; take it from the drops first, then from the inventory
        boolean planted = takeSeed(drops, state.getBlock());
        if (!planted) {
            var inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize() && !planted; i++) {
                planted = takeSeed(List.of(inventory.getItem(i)), state.getBlock());
            }
        }

        level.levelEvent(2001, pos, Block.getId(state)); // break particles and sound
        if (planted) level.setBlock(pos, young, 3);
        else level.removeBlock(pos, false);
        for (ItemStack stack : drops) {
            if (!stack.isEmpty()) Block.popResource(level, pos, stack);
        }
        if (Settings.HARVEST_HUNGER.on()) player.causeFoodExhaustion(0.05f);
    }

    private static boolean takeSeed(List<ItemStack> stacks, Block crop) {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem item && item.getBlock() == crop) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}
