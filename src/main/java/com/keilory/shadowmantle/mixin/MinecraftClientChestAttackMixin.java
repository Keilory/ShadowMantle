package com.keilory.shadowmantle.mixin;

import com.keilory.shadowmantle.config.ShadowMantleSettings;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientChestAttackMixin {
    @Shadow
    protected int attackCooldown;

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void shadowmantle$openChestWithAttack(CallbackInfoReturnable<Boolean> cir) {
        if (!ShadowMantleSettings.dungeonChestsOpenWithAttack) return;
        if (attackCooldown > 0) {
            cir.setReturnValue(false);
            return;
        }

        MinecraftClient client = (MinecraftClient) (Object) this;
        if (client.player == null || client.world == null || client.interactionManager == null
                || client.currentScreen != null
                || !(client.crosshairTarget instanceof BlockHitResult hit)) {
            return;
        }

        Block block = client.world.getBlockState(hit.getBlockPos()).getBlock();
        if (block != Blocks.CHEST && block != Blocks.TRAPPED_CHEST && block != Blocks.ENDER_CHEST) {
            return;
        }

        client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit);
        client.player.swingHand(Hand.MAIN_HAND);
        cir.setReturnValue(true);
    }
}
