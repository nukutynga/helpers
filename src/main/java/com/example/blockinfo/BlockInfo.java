package com.example.blockinfo;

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
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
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
        int x = (g.guiWidth() - text - left) / 2;
        g.fill(x - 4, 2, x + left + text + 4, Math.max(6 + lines.size() * 10, showIcon ? 24 : 0), 0x90000000);
        if (showIcon) g.item(icon, x, 5);
        for (int i = 0; i < lines.size(); i++) {
            boolean mod = Settings.INFO_MOD.on() && i == lines.size() - 1;
            int color = i == 0 ? 0xFFFFFFFF : mod ? 0xFF6C8CFF : 0xFFCCCCCC;
            g.text(client.font, lines.get(i), x + left, 5 + i * 10, color);
        }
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
        if (Settings.INFO_DETAILS.on()) {
            lines.add("Прочность: " + (hardness < 0 ? "неразрушим" : "" + hardness));
            lines.add("Защита от взрыва: " + state.getBlock().getExplosionResistance());
        }
    }
}
