package com.example.blockinfo;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.fabricmc.loader.api.FabricLoader;
import com.example.helpers.Settings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;

/** A small panel at the top of the screen describing the block under the crosshair. */
public class BlockInfo implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("blockinfo", "panel"), this::draw);
    }

    private void draw(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        if (!Settings.INFO.on() || client.player == null || client.level == null) return;
        if (Settings.INFO_SNEAK.on() && !client.player.isShiftKeyDown()) return;
        List<String> lines = new ArrayList<>();
        ItemStack icon = ItemStack.EMPTY;
        Identifier id;
        ItemEntity dropped = Settings.INFO_ITEMS.on() ? droppedItem(client) : null;
        if (dropped != null) {
            ItemStack stack = dropped.getItem();
            id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            icon = stack;
            lines.add(stack.getHoverName().getString());
            lines.add("Количество: " + stack.getCount());
        } else if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.level.getBlockState(hit.getBlockPos());
            id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            icon = new ItemStack(state.getBlock().asItem());
            describeBlock(client, state, hit.getBlockPos(), lines);
        } else if (Settings.INFO_MOBS.on() && client.hitResult instanceof EntityHitResult hit) {
            Entity entity = hit.getEntity();
            id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            // the spawn egg serves as the mob's icon, if it has one
            Item egg = BuiltInRegistries.ITEM.getValue(
                    Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_spawn_egg"));
            icon = new ItemStack(egg);
            lines.add(entity.getName().getString());
            if (entity instanceof LivingEntity living) {
                lines.add("Здоровье: " + (int) Math.ceil(living.getHealth()) + " / " + (int) living.getMaxHealth());
                if (living.getArmorValue() > 0) lines.add("Броня: " + living.getArmorValue());
            }
        } else {
            return;
        }
        if (Settings.INFO_MOD.on()) lines.add(modName(id.getNamespace()));

        int text = 0;
        for (String line : lines) text = Math.max(text, client.font.width(line));
        boolean showIcon = Settings.INFO_ICON.on() && !icon.isEmpty();
        int left = showIcon ? 22 : 0;
        float size = new float[]{1.0f, 0.75f, 0.55f}[Settings.INFO_SIZE.index()];
        int x = -(text + left) / 2;
        // drawn around the top middle of the screen and scaled from there
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, 2f);
        g.pose().scale(size, size);
        g.fill(x - 4, 0, x + left + text + 4, Math.max(4 + lines.size() * 10, showIcon ? 22 : 0), 0x90000000);
        if (showIcon) g.item(icon, x, 3);
        for (int i = 0; i < lines.size(); i++) {
            boolean mod = Settings.INFO_MOD.on() && i == lines.size() - 1;
            int color = i == 0 ? 0xFFFFFFFF : mod ? 0xFF6C8CFF : 0xFFCCCCCC;
            g.text(client.font, lines.get(i), x + left, 3 + i * 10, color);
        }
        g.pose().popMatrix();
    }

    /** The dropped item under the crosshair, no farther than the fourth block counting the player's own. */
    private static ItemEntity droppedItem(Minecraft client) {
        float pt = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = client.player.getEyePosition(pt);
        Vec3 end = eye.add(client.player.getViewVector(pt).scale(6));
        // a block or mob in front of the item hides it
        double best = client.hitResult != null && client.hitResult.getType() != HitResult.Type.MISS
                ? client.hitResult.getLocation().distanceTo(eye) + 0.2 : 6;
        BlockPos own = client.player.blockPosition();
        ItemEntity result = null;
        for (ItemEntity item : client.level.getEntitiesOfClass(ItemEntity.class,
                client.player.getBoundingBox().inflate(5))) {
            BlockPos pos = item.blockPosition();
            if (Math.abs(pos.getX() - own.getX()) > 3 || Math.abs(pos.getZ() - own.getZ()) > 3) continue;
            // the box is small, so it is widened a little to make aiming easier
            var point = item.getBoundingBox().inflate(0.15).clip(eye, end);
            if (point.isPresent() && point.get().distanceTo(eye) < best) {
                best = point.get().distanceTo(eye);
                result = item;
            }
        }
        return result;
    }

    private static String modName(String namespace) {
        // the scanners keep their old namespace but belong to Helpers
        String mod = namespace.equals("orescanner") ? "helpers" : namespace;
        return FabricLoader.getInstance().getModContainer(mod)
                .map(container -> container.getMetadata().getName()).orElse(namespace);
    }

    private static void describeBlock(Minecraft client, BlockState state, BlockPos pos, List<String> lines) {
        lines.add(state.getBlock().getName().getString());

        String tool = state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "кирка"
                : state.is(BlockTags.MINEABLE_WITH_AXE) ? "топор"
                : state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "лопата"
                : state.is(BlockTags.MINEABLE_WITH_HOE) ? "мотыга" : "любой";
        String level = state.is(BlockTags.NEEDS_DIAMOND_TOOL) ? " (алмазный+)"
                : state.is(BlockTags.NEEDS_IRON_TOOL) ? " (железный+)"
                : state.is(BlockTags.NEEDS_STONE_TOOL) ? " (каменный+)" : "";
        lines.add("Инструмент: " + tool + level);

        float hardness = state.getDestroySpeed(client.level, pos);
        if (state.requiresCorrectToolForDrops()) {
            lines.add(client.player.hasCorrectToolForDrops(state) ? "Дроп будет" : "Без нужного инструмента дропа нет");
        }
        if (Settings.INFO_HARDNESS.on()) {
            lines.add("Прочность: " + (hardness < 0 ? "неразрушим" : "" + hardness));
        }
        if (Settings.INFO_BLAST.on()) {
            lines.add("Защита от взрыва: " + state.getBlock().getExplosionResistance());
        }
    }
}
