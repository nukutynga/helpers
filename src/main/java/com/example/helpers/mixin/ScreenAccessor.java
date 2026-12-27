package com.example.helpers.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface ScreenAccessor {
    @Invoker("getHoveredSlot")
    SlotWidget helpers$hoveredSlot();

    @Accessor("leftPos")
    int helpers$left();

    @Accessor("topPos")
    int helpers$top();

    @Accessor("imageWidth")
    int helpers$width();
}
