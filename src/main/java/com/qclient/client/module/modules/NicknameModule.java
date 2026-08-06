package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.StringSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Text;

/**
 * Purely client-side, local-only nickname override.
 * Replaces occurrences of the local player's real name with a custom
 * string ONLY in text rendered on this client. Does not send anything
 * to the server and does not change what other players see.
 */
public class NicknameModule extends Module {
    public static NicknameModule INSTANCE;

    public final StringSetting nicknameSetting = new StringSetting(
            "Name",
            "Text to show locally instead of your real username",
            "qClient"
    );

    public NicknameModule() {
        super("Name Protect", "Displays a custom name locally instead of your username", Category.PLAYER);
        addSetting(nicknameSetting);
        INSTANCE = this;
    }

    public String getNickname() {
        return nicknameSetting.get();
    }

    public boolean isActive() {
        return isEnabled() && nicknameSetting.get() != null && !nicknameSetting.get().isEmpty();
    }

    public String getRealName() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSession() != null) {
            return mc.getSession().getUsername();
        }
        return null;
    }

    public static Text replaceNameInText(Text text) {
        NicknameModule module = NicknameModule.INSTANCE;
        if (module == null || !module.isActive()) return text;
        String realName = module.getRealName();
        String nickname = module.getNickname();
        if (realName == null || realName.isEmpty() || nickname == null || nickname.isEmpty()) return text;
        if (!text.getString().contains(realName)) return text;
        return replaceSubstringInText(text, realName, nickname);
    }

    private static Text replaceSubstringInText(Text text, String target, String replacement) {
        MutableText result;
        String ownText = getOwnPlainText(text);
        if (ownText != null) {
            String replaced = ownText.replace(target, replacement);
            result = Text.literal(replaced).setStyle(text.getStyle());
        } else {
            result = text.copyContentOnly().setStyle(text.getStyle());
        }
        for (Text sibling : text.getSiblings()) {
            result.append(replaceSubstringInText(sibling, target, replacement));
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