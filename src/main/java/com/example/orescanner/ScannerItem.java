package com.example.orescanner;

import com.example.helpers.Settings;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ScannerItem extends Item {
    private static final String[] FILTERS = {"всё", "без угля", "только редкое", "алмазы и обломки"};

    private final int tier;

    public ScannerItem(int tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    // balance per tier: copper, gold, diamond
    private int radius() { return new int[]{9, 17, 25}[tier - 1]; }
    private int veins() { return new int[]{4, 6, 8}[tier - 1]; }
    private int fuel() { return tier; }
    private int showTicks() { return new int[]{80, 100, 120}[tier - 1]; }
    private int cooldown() { return new int[]{240, 320, 400}[tier - 1] * Settings.SCANNER_COOLDOWN.number() / 100; }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!Settings.SCANNER.on()) return InteractionResult.PASS;
        if (tier == 3 && player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer server) {
                int next = (filter(stack) + 1) % FILTERS.length;
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("filter", next));
                server.sendOverlayMessage(Component.literal("Фильтр: " + FILTERS[next]));
            }
            return InteractionResult.SUCCESS;
        }
        if (!player.isCreative() && Settings.SCANNER_FUEL.on() && !takeFuel(player, false)) {
            if (player instanceof ServerPlayer server) {
                server.sendOverlayMessage(Component.literal("Нужно топливо: " + fuel()
                        + " редстоуна или аметиста" + (tier == 1 ? " (или угля)" : "")));
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 20; // hold for one second
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level.isClientSide() || !(user instanceof ServerPlayer player)) return stack;
        if (!player.isCreative() && Settings.SCANNER_FUEL.on() && !takeFuel(player, true)) return stack;

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.6f);
        List<Pulse.Hit> hits = scan(level, player.blockPosition(), filter(stack));
        if (!hits.isEmpty()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.4f);
        }
        player.sendOverlayMessage(Component.literal(hits.isEmpty() ? "Тишина..." : "Есть отклик"));
        if (ServerPlayNetworking.canSend(player, Pulse.TYPE)) {
            ServerPlayNetworking.send(player, new Pulse(showTicks(), hits));
        }
        // one shared cooldown, so carrying several scanners doesn't help
        if (cooldown() > 0) for (Item item : OreScanner.SCANNERS) player.getCooldowns().addCooldown(new ItemStack(item), cooldown());
        return stack;
    }

    private static int filter(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("filter", 0);
    }

    private boolean fits(Item item) {
        return item == Items.REDSTONE || item == Items.AMETHYST_SHARD || (tier == 1 && item == Items.COAL);
    }

    private boolean takeFuel(Player player, boolean consume) {
        var inventory = player.getInventory();
        int left = fuel();
        // any mix of accepted fuels works
        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || !fits(stack.getItem())) continue;
            int used = Math.min(left, stack.getCount());
            left -= used;
            if (consume) stack.shrink(used);
        }
        return left == 0;
    }

    private boolean visible(Ore ore, int filter) {
        if (ore.tier > tier) return false;
        if (tier < 3) return true;
        return switch (filter) {
            case 1 -> ore != Ore.COAL;
            case 2 -> ore.tier >= 2;
            case 3 -> ore == Ore.DIAMOND || ore == Ore.DEBRIS;
            default -> true;
        };
    }

    private static Ore oreAt(Level level, BlockPos pos) {
        return Ore.of(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath());
    }

    /** Returns the blocks of the nearest veins. */
    private List<Pulse.Hit> scan(Level level, BlockPos center, int filter) {
        int r = radius();
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            double distance = p.distSqr(center);
            if (distance > r * r || !level.hasChunkAt(p)) continue;
            Ore ore = oreAt(level, p);
            // ancient debris is precious: shorter range
            if (ore == null || !visible(ore, filter) || (ore == Ore.DEBRIS && distance > 16 * 16)) continue;
            found.add(p.immutable());
        }
        found.sort(Comparator.comparingDouble(p -> p.distSqr(center)));

        Set<BlockPos> left = new HashSet<>(found);
        List<Pulse.Hit> hits = new ArrayList<>();
        int count = 0;
        for (BlockPos start : found) {
            if (count >= veins() || hits.size() >= 160) break;
            if (!left.remove(start)) continue;
            count++;
            Ore ore = oreAt(level, start);
            // the copper scanner doesn't tell ores apart
            int color = tier == 1 ? 0xFFB0B0A0 : ore.color;
            List<BlockPos> vein = new ArrayList<>(List.of(start));
            for (int i = 0; i < vein.size(); i++) {
                BlockPos from = vein.get(i);
                for (BlockPos near : BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(1, 1, 1))) {
                    if (left.contains(near) && oreAt(level, near) == ore) {
                        BlockPos next = near.immutable();
                        left.remove(next);
                        vein.add(next);
                    }
                }
            }
            for (BlockPos p : vein) hits.add(new Pulse.Hit(p, color));
        }
        return hits;
    }
}
