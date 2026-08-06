package com.qclient.client.mixin;

import com.qclient.client.module.modules.NicknameModule;
import com.qclient.client.util.ChatMessageCallback;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.MutableText;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatHud.class)
public abstract class ChatPlaceholderMixin {

    @ModifyVariable(method = "addMessage", at = @At("HEAD"), ordinal = 0)
    private Text qclient$replaceNamesAndPlaceholders(Text message) {
        ChatMessageCallback.fire(message.getString());

        NicknameModule module = NicknameModule.INSTANCE;
        if (module == null || !module.isActive()) return message;

        Text result = NicknameModule.replaceNameInText(message);

        String nickname = module.getNickname();
        if (nickname == null || nickname.isEmpty()) return result;

        String raw = result.getString();
        if (raw.contains("%player_name%") || raw.contains("%player%")) {
            result = rebuildWithReplacement(result, nickname);
        }

        return result;
    }

    private static MutableText rebuildWithReplacement(Text text, String nickname) {
        MutableText result;
        String ownText = getOwnPlainText(text);

        if (ownText != null) {
            String replaced = ownText
                    .replace("%player_name%", nickname)
                    .replace("%player%", nickname);
            result = Text.literal(replaced).setStyle(text.getStyle());
        } else {
            result = text.copyContentOnly().setStyle(text.getStyle());
        }

        for (Text sibling : text.getSiblings()) {
            result.append(rebuildWithReplacement(sibling, nickname));
        }

        return result;
    }

    private static String getOwnPlainText(Text text) {
        if (text.getContent() instanceof PlainTextContent plainContent) {
            return plainContent.string();
        }
        return null;
    }
}