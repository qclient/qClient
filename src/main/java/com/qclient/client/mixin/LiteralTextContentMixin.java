package com.qclient.client.mixin;

import net.minecraft.text.PlainTextContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlainTextContent.Literal.class)
public class LiteralTextContentMixin {

    // ---------------------------------------------------------
    // Paste your existing @Inject, @ModifyVariable, or @Redirect
    // methods down below!
    // ---------------------------------------------------------

    // ⚠️ NOTE FOR 1.21.8:
    // Because PlainTextContent.Literal is now a Java Record, the underlying
    // method names have changed. For example, the method to retrieve the
    // raw string is now simply called `string()`.
    //
    // Make sure your @Inject(method = "...") strings are updated to match
    // the new 1.21.8 Yarn mappings!

}