package com.qclient.client.mixin;

import com.qclient.client.module.modules.FreecamModule;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void qclient$onTick(CallbackInfo ci) {
        FreecamModule fc = FreecamModule.INSTANCE;
        if (fc == null || !fc.isEnabled()) {
            return;
        }

        KeyboardInput self = (KeyboardInput) (Object) this;

        // Logic from file 2: Block movement when freecam is enabled
        if (true) { // Or add a specific check for the move blocking feature
            InputAccessor accessor = (InputAccessor) this;
            accessor.setMovementVector(Vec2f.ZERO);

            // Logic from file 1: Handle Auto Sneak override if enabled
            if (fc.autoSneak.get()) {
                self.playerInput = new PlayerInput(
                        false, false, false, false, false,
                        true, // Force sneak
                        false
                );
            } else {
                // Otherwise clear input as requested in file 2
                accessor.setPlayerInput(new PlayerInput(false, false, false, false, false, false, false));
            }
        }
    }
}