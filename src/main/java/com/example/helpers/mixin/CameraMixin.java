package com.example.helpers.mixin;

import com.example.zoom.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "calculateFov(F)F", at = @At("RETURN"), cancellable = true)
    private void helpers$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Zoom.apply(cir.getReturnValueF()));
    }
}
