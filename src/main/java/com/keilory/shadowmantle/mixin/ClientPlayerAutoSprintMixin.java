package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerAutoSprintMixin {
    @Shadow
    @Final
    protected MinecraftClient client;

    @Shadow
    public Input input;

    @Invoker("canSprint")
    protected abstract boolean shadowmantle$canSprint();

    @Inject(method = "tickMovement", at = @At("TAIL"))
    private void shadowmantle$autoSprint(CallbackInfo ci) {
        if (!ShadowMantleSettings.autoSprintEnabled || client.currentScreen != null || input == null) {
            return;
        }

        boolean movingForward = input.hasForwardMovement()
                && input.playerInput.forward()
                && !input.playerInput.backward();
        boolean shouldSprint = movingForward
                && !input.playerInput.sneak()
                && shadowmantle$canSprint();

        ((ClientPlayerEntity) (Object) this).setSprinting(shouldSprint);
    }
}
