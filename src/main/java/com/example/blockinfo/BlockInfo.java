package com.example.blockinfo;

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
        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

        BlockState state = client.level.getBlockState(hit.getBlockPos());
        List<String> lines = new ArrayList<>();
        lines.add(state.getBlock().getName().getString());

        String tool = state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "кирка"
                : state.is(BlockTags.MINEABLE_WITH_AXE) ? "топор"
                : state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "лопата"
                : state.is(BlockTags.MINEABLE_WITH_HOE) ? "мотыга" : "любой";
        String level = state.is(BlockTags.NEEDS_DIAMOND_TOOL) ? " (алмазный+)"
                : state.is(BlockTags.NEEDS_IRON_TOOL) ? " (железный+)"
                : state.is(BlockTags.NEEDS_STONE_TOOL) ? " (каменный+)" : "";
        lines.add("Инструмент: " + tool + level);

        float hardness = state.getDestroySpeed(client.level, hit.getBlockPos());
        if (state.requiresCorrectToolForDrops()) {
            lines.add(client.player.hasCorrectToolForDrops(state) ? "Дроп будет" : "Без нужного инструмента дропа нет");
        }
        if (Settings.INFO_DETAILS.on()) {
            lines.add("Прочность: " + (hardness < 0 ? "неразрушим" : "" + hardness));
            lines.add("Защита от взрыва: " + state.getBlock().getExplosionResistance());
        }

        int width = 0;
        for (String line : lines) width = Math.max(width, client.font.width(line));
        int x = (g.guiWidth() - width) / 2;
        g.fill(x - 4, 2, x + width + 4, 6 + lines.size() * 10, 0x90000000);
        for (int i = 0; i < lines.size(); i++) {
            g.text(client.font, lines.get(i), x, 5 + i * 10, i == 0 ? 0xFFFFFFFF : 0xFFCCCCCC);
        }
    }
}
