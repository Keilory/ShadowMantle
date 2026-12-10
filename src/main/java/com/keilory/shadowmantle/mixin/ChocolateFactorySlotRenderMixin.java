package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.core.feature.ChocolateFactoryFeature;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HandledScreen.class)
public abstract class ChocolateFactorySlotRenderMixin {
    @Inject(method = "drawSlot", at = @At("HEAD"))
    private void shadowmantle$highlightBestRabbit(DrawContext context, Slot slot, CallbackInfo ci) {
        HandledScreen<?> screen = (HandledScreen<?>) (Object) this;
        HandledScreenAccessor accessor = (HandledScreenAccessor) screen;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(-accessor.fakePixel$getX(), -accessor.fakePixel$getY());
        ChocolateFactoryFeature.renderSlotHighlight(screen, context, slot);
        context.getMatrices().popMatrix();
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void shadowmantle$promoteRabbitOnScroll(double mouseX, double mouseY,
                                                   double horizontalAmount, double verticalAmount,
                                                   CallbackInfoReturnable<Boolean> cir) {
        HandledScreen<?> screen = (HandledScreen<?>) (Object) this;
        if (ChocolateFactoryFeature.handleMouseScroll(
                screen, mouseX, mouseY, verticalAmount)) {
            cir.setReturnValue(true);
        }
    }
}
