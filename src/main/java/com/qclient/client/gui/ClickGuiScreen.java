package com.qclient.client.gui;

import com.qclient.client.QClient;
import com.qclient.client.ConfigManager;
import com.qclient.client.gui.RenderUtil;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.ModuleManager;
import com.qclient.client.module.modules.BlockEspModule;
import com.qclient.client.module.modules.ChunkFinderModule;
import com.qclient.client.module.modules.FakeStashEspModule;
import com.qclient.client.module.modules.HoleEspModule;
import com.qclient.client.module.modules.PearlPredictModule;
import com.qclient.client.module.modules.PlayerEspModule;
import com.qclient.client.module.modules.RotatedDeepslateEspModule;
import com.qclient.client.module.modules.SpawnerEspModule;
import com.qclient.client.module.modules.StorageEspModule;
import com.qclient.client.module.settings.BooleanSetting;
import com.qclient.client.module.settings.ColorSetting;
import com.qclient.client.module.settings.NumberSetting;
import com.qclient.client.module.settings.Setting;
import com.qclient.client.module.settings.StringSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.CharInput;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ClickGuiScreen extends Screen {

    private final GuiManager guiManager;
    private final ModuleManager moduleManager;
    private final ConfigManager configManager;

    private static final Style CUSTOM_FONT_STYLE = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("qclient", "minecraft_ten")));

    private static final int PANEL_WIDTH = 130;
    private static final int HEADER_HEIGHT = 18;
    private static final int ROW_HEIGHT = 18;

    private static final int SETTINGS_INDENT = 8;
    private static final int SETTINGS_ROW_PAD_TOP = 4;
    private static final int SETTINGS_ROW_PAD_BOTTOM = 4;
    private static final int SLIDER_ROW_HEIGHT = 22;
    private static final int NORMAL_ROW_HEIGHT = 18;

    private static final float ANIM_SPEED = 15.0f;
    private static final float EXPAND_ANIM_SPEED = 15.0f;

    private int accentColor;

    private static final int BASE_TEXT_WHITE = 0xFFFFFFFF;
    private static final int BASE_BG         = 0xFF0B0B0C;
    private static final int BASE_HEADER     = 0xFF080808;
    private static final int BASE_SETTINGS_BG= 0xFF080809;
    private static final int BASE_TOOLTIP_BG = 0xFF110E14;

    private static final int COLOR_TEXT_GRAY    = 0xFFE0E0E0;
    private static final int TOGGLE_TINT_ALPHA  = 0x1E000000;
    private static final int BACKDROP_ALPHA     = 45;

    private int colorTextWhite;
    private int colorBg;
    private int colorHeader;
    private int colorSettingsBg;
    private int colorTooltipBg;
    private int topBarBorder;

    private static final int BOTTOM_BAR_PAD  = 12;
    private static final int TOP_BTN_HEIGHT = 22;
    private static final int TOP_BTN_GAP = 12;

    private long lastClickTime = 0;
    private long lastFrameTime = System.currentTimeMillis();
    private static final long CLICK_COOLDOWN_MS = 150;
    private static final int CLICK_CONSUMED = -1;

    private Category dragging = null;
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;

    private final Set<Module> expandedModules = new HashSet<>();
    private final Map<Module, Float> expandAnim = new HashMap<>();

    private static Module keybindTarget = null;
    private static boolean waitingForKey = false;
    private boolean menuKeybindWaiting = false;

    private Setting<?> draggedSetting = null;
    private int draggedRowX = 0;
    private int draggedRowW = 0;

    private Setting<?> stringSettingEditTarget = null;
    private StringBuilder stringSettingEditBuffer = new StringBuilder();
    private boolean stringSettingEditActive = false;

    private final Map<Object, Float> hoverStates = new HashMap<>();
    private final Map<Module, Float> toggleAnim = new HashMap<>();

    private String activeTooltip = null;
    private int tooltipX = 0;
    private int tooltipY = 0;

    private static int searchX = 20;
    private static int searchY = 160;
    private static boolean searchCollapsed = false;
    private boolean draggingSearch = false;
    private boolean searchFieldFocused = false;
    private String searchQuery = "";

    public static int getSearchX() {
        return searchX;
    }

    public static int getSearchY() {
        return searchY;
    }

    public static boolean isSearchCollapsed() {
        return searchCollapsed;
    }

    public static void setSearchState(int x, int y, boolean collapsed) {
        searchX = x;
        searchY = y;
        searchCollapsed = collapsed;
    }

    private String configureSearchQuery = "";
    private boolean configureSearchFocused = false;
    private int configureScrollOffset = 0;

    private boolean resetConfirmPending = false;

    private float colorPickerAnim = 0f;
    private float macroMenuAnim = 0f;
    private float configureAnim = 0f;

    private boolean colorPickerOpen = false;
    private boolean editingBlockColor = false;
    private int blockColorIndex = -1;
    private ColorSetting colorSettingTarget = null;
    private float pickerHue = 0f;
    private float pickerSat = 0f;
    private float pickerVal = 0f;
    private boolean pickerRainbow = false;
    private int pickerOriginalColor = 0xFFAA99DD;
    private boolean draggingSv = false;
    private boolean draggingHue = false;
    private static final int PICKER_W = 210;
    private static final int PICKER_H = 216;
    private static final int PICKER_SV_SIZE = 130;

    private boolean macroMenuOpen = false;
    private List<Macro> macros;
    private Macro macroKeybindTarget = null;
    private boolean macroWaitingForKey = false;
    private Macro macroMessageEditTarget = null;
    private StringBuilder macroEditBuffer = new StringBuilder();
    private boolean macroMessageEditActive = false;

    private static final int MACRO_MENU_W = 360;
    private static final int MACRO_MENU_H = 270;
    private static final int MACRO_PAD = 14;
    private static final int MACRO_TITLE_H = 26;
    private static final int MACRO_COL_HEADER_H = 16;
    private static final int MACRO_ROW_H = 22;
    private static final int MACRO_ROW_GAP = 6;
    private static final int MACRO_KEY_W = 54;
    private static final int MACRO_DEL_SIZE = 20;
    private static final int MACRO_COL_GAP = 6;
    private static final int MACRO_BTN_H = 22;
    private static final int MACRO_BTN_GAP = 8;
    private static final int MACRO_ADD_BTN_W = 80;
    private static final int MACRO_CANCEL_BTN_W = 58;
    private static final int MACRO_SAVE_BTN_W = 50;

    private static final int MACRO_BOX_BG = 0xFF121214;
    private static final int MACRO_KEY_BG = 0xFF37373D;
    private static final int MACRO_DEL_BG = 0xFFB33A3A;
    private static final int MACRO_CANCEL_BG = 0xFF2A2A30;

    private Module currentConfigureModule = null;
    private static final int CONFIGURE_MENU_W = 280;
    private static final int CONFIGURE_MENU_H = 360;
    private static final int CONFIGURE_PAD = 14;
    private static final int CONFIGURE_TITLE_H = 26;
    private static final int CONFIGURE_ROW_H = 24;
    private static final int CONFIGURE_ROW_GAP = 6;
    private static final int CONFIGURE_BTN_H = 22;

    private static final Category[] CATS = {
            Category.DONUT, Category.COMBAT, Category.PLAYER, Category.QCLIENT, Category.RENDER
    };

    public static class Macro {
        public String message;
        public int keybind;

        public Macro(String message, int keybind) {
            this.message = message;
            this.keybind = keybind;
        }

        public String getKeybindName() {
            return Module.getKeyName(keybind);
        }
    }

    public ClickGuiScreen(GuiManager guiManager, ModuleManager moduleManager, ConfigManager configManager) {
        super(Text.literal("QClient"));
        this.guiManager = guiManager;
        this.moduleManager = moduleManager;
        this.configManager = configManager;
        this.accentColor = guiManager.getAccentColor();
        this.macros = guiManager.getMacros();
        recomputeDerivedPalette();
    }

    private static final Set<Integer> macroKeysHeld = new HashSet<>();

    public static void tickMacros(GuiManager guiManager) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.getWindow() == null) return;
        if (client.currentScreen != null) {
            macroKeysHeld.clear();
            return;
        }

        long handle = client.getWindow().getHandle();
        for (Macro macro : guiManager.getMacros()) {
            if (macro.keybind == GLFW.GLFW_KEY_UNKNOWN || macro.message.isEmpty()) continue;
            boolean down = GLFW.glfwGetKey(handle, macro.keybind) == GLFW.GLFW_PRESS;
            boolean wasDown = macroKeysHeld.contains(macro.keybind);

            if (down && !wasDown) {
                String msg = macro.message;
                if (msg.startsWith("/")) {
                    client.player.networkHandler.sendChatCommand(msg.substring(1));
                } else {
                    client.player.networkHandler.sendChatMessage(msg);
                }
            }
            if (down) macroKeysHeld.add(macro.keybind);
            else macroKeysHeld.remove(macro.keybind);
        }
    }

    private void recomputeDerivedPalette() {
        colorTextWhite   = BASE_TEXT_WHITE;
        colorBg          = BASE_BG;
        colorHeader      = BASE_HEADER;
        colorSettingsBg  = BASE_SETTINGS_BG;
        colorTooltipBg   = BASE_TOOLTIP_BG;
        topBarBorder = withAlpha(accentColor, 0xA0);
    }

    private static int withAlpha(int color, int alpha) {
        alpha = MathHelper.clamp(alpha, 0, 255);
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private static int scaleAlpha(int color, float t) {
        int a = (color >>> 24) & 0xFF;
        int scaled = MathHelper.clamp((int) (a * t), 0, 255);
        return (scaled << 24) | (color & 0x00FFFFFF);
    }

    private static int lerpColor(int a, int b, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        int aA = (a >> 24) & 0xFF, aR = (a >> 16) & 0xFF, aG = (a >> 8) & 0xFF, aB = a & 0xFF;
        int bA = (b >> 24) & 0xFF, bR = (b >> 16) & 0xFF, bG = (b >> 8) & 0xFF, bB = b & 0xFF;
        int oA = (int) (aA + (bA - aA) * t);
        int oR = (int) (aR + (bR - aR) * t);
        int oG = (int) (aG + (bG - aG) * t);
        int oB = (int) (aB + (bB - aB) * t);
        return (oA << 24) | (oR << 16) | (oG << 8) | oB;
    }

    private static int hsvToRgb(float h, float s, float v) {
        h = h % 360f;
        if (h < 0) h += 360f;
        s = MathHelper.clamp(s, 0f, 1f);
        v = MathHelper.clamp(v, 0f, 1f);

        float c = v * s;
        float x = c * (1 - Math.abs((h / 60f) % 2 - 1));
        float m = v - c;
        float r, g, b;
        if (h < 60)       { r = c; g = x; b = 0; }
        else if (h < 120)  { r = x; g = c; b = 0; }
        else if (h < 180)  { r = 0; g = c; b = x; }
        else if (h < 240)  { r = 0; g = x; b = c; }
        else if (h < 300)  { r = x; g = 0; b = c; }
        else               { r = c; g = 0; b = x; }

        int R = Math.round((r + m) * 255f);
        int G = Math.round((g + m) * 255f);
        int B = Math.round((b + m) * 255f);
        return 0xFF000000 | (R << 16) | (G << 8) | B;
    }

    private static float[] rgbToHsv(int argb) {
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        float h;
        if (delta == 0) h = 0;
        else if (max == r) h = 60 * (((g - b) / delta) % 6);
        else if (max == g) h = 60 * (((b - r) / delta) + 2);
        else h = 60 * (((r - g) / delta) + 4);
        if (h < 0) h += 360;

        float s = max == 0 ? 0 : delta / max;
        float v = max;
        return new float[]{h, s, v};
    }

    private float getHoverProgress(Object target, boolean hovered, float dt) {
        float current = hoverStates.getOrDefault(target, 0f);
        float targetVal = hovered ? 1f : 0f;
        current += (targetVal - current) * dt * ANIM_SPEED;
        hoverStates.put(target, current);
        return current;
    }

    private int getDefaultFontTextWidth(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.textRenderer.getWidth(text);
    }

    private void drawCustomFontText(DrawContext ctx, String text, int x, int y, int color, boolean shadow) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (shadow) {
            ctx.drawTextWithShadow(mc.textRenderer, text, x, y, color);
        } else {
            ctx.drawText(mc.textRenderer, text, x, y, color, false);
        }
    }

    private int getMinecraftTenTextWidth(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.textRenderer.getWidth(Text.literal(text).setStyle(CUSTOM_FONT_STYLE));
    }

    private void drawMinecraftTenText(DrawContext ctx, String text, int x, int y, int color, boolean shadow) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Text literal = Text.literal(text).setStyle(CUSTOM_FONT_STYLE);
        if (shadow) {
            ctx.drawTextWithShadow(mc.textRenderer, literal, x, y, color);
        } else {
            ctx.drawText(mc.textRenderer, literal, x, y, color, false);
        }
    }

    private static String toTitleCase(String text) {
        if (text == null || text.isEmpty()) return text;
        StringBuilder sb = new StringBuilder(text.length());
        boolean newWord = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '_' || c == '-' || Character.isWhitespace(c)) {
                sb.append(' ');
                newWord = true;
            } else if (newWord) {
                sb.append(Character.toUpperCase(c));
                newWord = false;
            } else if (Character.isUpperCase(c) && i > 0 && Character.isLowerCase(text.charAt(i - 1))) {
                sb.append(' ').append(Character.toLowerCase(c));
            } else {
                sb.append(Character.toLowerCase(c));
            }
        }
        return sb.toString().trim();
    }

    private int mouseX() {
        return (int) (client.mouse.getX() * client.getWindow().getScaledWidth() / client.getWindow().getWidth());
    }

    private int mouseY() {
        return (int) (client.mouse.getY() * client.getWindow().getScaledHeight() / client.getWindow().getHeight());
    }

    private boolean inRect(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void saveConfig() {
        if (QClient.getInstance() != null) {
            QClient.getInstance().getConfigManager().save(moduleManager, guiManager);
        }
    }

    private void fillRoundedRect(DrawContext ctx, int x, int y, int w, int h, int color, int radius) {
        RenderUtil.drawRoundedRect(ctx, x, y, w, h, Math.min(radius, Math.min(w, h) / 2), color, false);
    }

    private String[] getBlockNames(Module m) {
        if (m instanceof StorageEspModule) return StorageEspModule.BLOCK_NAMES;
        if (m instanceof SpawnerEspModule) return SpawnerEspModule.BLOCK_NAMES;
        if (m instanceof RotatedDeepslateEspModule) return RotatedDeepslateEspModule.BLOCK_NAMES;
        if (m instanceof ChunkFinderModule) return ChunkFinderModule.BLOCK_NAMES;
        if (m instanceof PlayerEspModule) return PlayerEspModule.BLOCK_NAMES;
        if (m instanceof BlockEspModule) return BlockEspModule.BLOCK_NAMES;
        if (m instanceof FakeStashEspModule) return FakeStashEspModule.BLOCK_NAMES;
        if (m instanceof HoleEspModule) return HoleEspModule.BLOCK_NAMES;
        if (m instanceof PearlPredictModule) return PearlPredictModule.BLOCK_NAMES;
        return null;
    }

    private boolean[] getBlockEnabled(Module m) {
        if (m instanceof StorageEspModule) return ((StorageEspModule) m).blockEnabled;
        if (m instanceof SpawnerEspModule) return ((SpawnerEspModule) m).blockEnabled;
        if (m instanceof RotatedDeepslateEspModule) return ((RotatedDeepslateEspModule) m).blockEnabled;
        if (m instanceof ChunkFinderModule) return ((ChunkFinderModule) m).blockEnabled;
        if (m instanceof PlayerEspModule) return ((PlayerEspModule) m).blockEnabled;
        if (m instanceof BlockEspModule) return ((BlockEspModule) m).blockEnabled;
        if (m instanceof FakeStashEspModule) return ((FakeStashEspModule) m).blockEnabled;
        if (m instanceof HoleEspModule) return ((HoleEspModule) m).blockEnabled;
        if (m instanceof PearlPredictModule) return ((PearlPredictModule) m).blockEnabled;
        return null;
    }

    private int[] getBlockColor(Module m) {
        if (m instanceof StorageEspModule) return ((StorageEspModule) m).blockColor;
        if (m instanceof SpawnerEspModule) return ((SpawnerEspModule) m).blockColor;
        if (m instanceof RotatedDeepslateEspModule) return ((RotatedDeepslateEspModule) m).blockColor;
        if (m instanceof ChunkFinderModule) return ((ChunkFinderModule) m).blockColor;
        if (m instanceof PlayerEspModule) return ((PlayerEspModule) m).blockColor;
        if (m instanceof BlockEspModule) return ((BlockEspModule) m).blockColor;
        if (m instanceof FakeStashEspModule) return ((FakeStashEspModule) m).blockColor;
        if (m instanceof HoleEspModule) return ((HoleEspModule) m).blockColor;
        if (m instanceof PearlPredictModule) return ((PearlPredictModule) m).blockColor;
        return null;
    }

    private ItemStack[] getBlockIcons(Module m) {
        if (m instanceof BlockEspModule) return BlockEspModule.BLOCK_ICONS;
        if (m instanceof SpawnerEspModule) return new ItemStack[]{ new ItemStack(Items.SPAWNER) };
        if (m instanceof ChunkFinderModule) return new ItemStack[]{ new ItemStack(Items.GRASS_BLOCK) };
        if (m instanceof FakeStashEspModule) return new ItemStack[]{ new ItemStack(Items.CHEST) };
        if (m instanceof HoleEspModule) return new ItemStack[]{ new ItemStack(Items.OBSIDIAN) };
        if (m instanceof PearlPredictModule) return new ItemStack[]{ new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.ENDER_PEARL) };
        return null;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        drawOverlay(context, 1.0f);
        super.render(context, mouseX, mouseY, delta);
    }

    public void drawOverlay(DrawContext ctx, float progress) {
        activeTooltip = null;
        accentColor = guiManager.getAccentColor();
        recomputeDerivedPalette();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;

        long now = System.currentTimeMillis();
        float dt = Math.min((now - lastFrameTime) / 1000f, 0.05f);
        lastFrameTime = now;

        float eased = MathHelper.clamp(progress, 0f, 1f);
        eased = eased * eased * (3f - 2f * eased);

        int alpha = (int) (255 * eased);
        int slide = (int) (10 * (1f - eased));

        updateAnimations(dt);

        if (colorPickerOpen || colorPickerAnim > 0.001f) {
            if (colorPickerOpen) colorPickerAnim = Math.min(1f, colorPickerAnim + dt * 12f);
            else colorPickerAnim = Math.max(0f, colorPickerAnim - dt * 12f);
            drawColorPicker(ctx, (int)(alpha * colorPickerAnim));
            if (colorPickerAnim <= 0.001f && !colorPickerOpen) {}
            else return;
        }

        if (macroMenuOpen || macroMenuAnim > 0.001f) {
            if (macroMenuOpen) macroMenuAnim = Math.min(1f, macroMenuAnim + dt * 12f);
            else macroMenuAnim = Math.max(0f, macroMenuAnim - dt * 12f);
            drawMacroMenu(ctx, (int)(alpha * macroMenuAnim));
            if (macroMenuAnim <= 0.001f && !macroMenuOpen) {}
            else return;
        }

        if (currentConfigureModule != null || configureAnim > 0.001f) {
            if (currentConfigureModule != null) configureAnim = Math.min(1f, configureAnim + dt * 12f);
            else configureAnim = Math.max(0f, configureAnim - dt * 12f);
            drawConfigureMenu(ctx, (int)(alpha * configureAnim));
            if (configureAnim <= 0.001f && currentConfigureModule == null) {}
            else return;
        }

        int backdrop = withAlpha(0x000000, (int) (BACKDROP_ALPHA * eased * 0.8f));
        ctx.fill(0, 0, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), backdrop);

        drawTopBar(ctx, alpha, dt);

        for (Category c : CATS) {
            int[] st = guiManager.getPanelState(c);
            int x = st[0];
            int y = st[1] + slide;
            boolean collapsed = st[2] == 1;
            drawPanel(ctx, c, x, y, alpha, collapsed);
        }

        if (!searchCollapsed) {
            drawSearchPanel(ctx, searchX, searchY + slide, alpha, searchCollapsed, dt);
        } else {
            drawSearchPanel(ctx, searchX, searchY + slide, alpha, searchCollapsed, dt);
        }

        if (activeTooltip != null) {
            tooltipX = mouseX() + 8;
            tooltipY = mouseY() + 8;
            drawTooltip(ctx, activeTooltip);
        }
    }

    private void updateAnimations(float dt) {
        for (Category c : CATS) {
            for (Module m : moduleManager.getByCategory(c)) {
                float curToggle = toggleAnim.getOrDefault(m, m.isEnabled() ? 1f : 0f);
                float targetToggle = m.isEnabled() ? 1f : 0f;
                curToggle += (targetToggle - curToggle) * dt * ANIM_SPEED;
                toggleAnim.put(m, curToggle);
            }
        }

        for (Module m : getSearchModules()) {
            float curToggle = toggleAnim.getOrDefault(m, m.isEnabled() ? 1f : 0f);
            float targetToggle = m.isEnabled() ? 1f : 0f;
            curToggle += (targetToggle - curToggle) * dt * ANIM_SPEED;
            toggleAnim.put(m, curToggle);
        }

        if (!expandAnim.isEmpty() || !expandedModules.isEmpty()) {
            Set<Module> tracked = new HashSet<>(expandAnim.keySet());
            tracked.addAll(expandedModules);
            for (Module m : tracked) {
                float cur = expandAnim.getOrDefault(m, expandedModules.contains(m) ? 1f : 0f);
                float target = expandedModules.contains(m) ? 1f : 0f;
                cur += (target - cur) * dt * EXPAND_ANIM_SPEED;
                if (Math.abs(cur - target) < 0.002f) cur = target;
                if (cur <= 0f && target == 0f) {
                    expandAnim.remove(m);
                } else {
                    expandAnim.put(m, cur);
                }
            }
        }
    }

    private void drawTopBar(DrawContext ctx, int alpha, float dt) {
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();
        int barY = h - TOP_BTN_HEIGHT - BOTTOM_BAR_PAD;

        int wMacros = getMinecraftTenTextWidth("Macros") + 24;
        int wColor = getMinecraftTenTextWidth("Color") + 24;

        String resetText = resetConfirmPending ? "Confirm?" : "Reset";
        int wReset = getMinecraftTenTextWidth(resetText) + 24;

        int totalW = wMacros + wColor + wReset + TOP_BTN_GAP * 2;
        int startX = (w - totalW) / 2;

        int currentX = startX;
        drawTopPillButton(ctx, "Macros", "top_macros", currentX, barY, wMacros, TOP_BTN_HEIGHT, alpha, dt, macroMenuOpen);

        currentX += wMacros + TOP_BTN_GAP;
        drawTopPillButton(ctx, "Color", "top_color", currentX, barY, wColor, TOP_BTN_HEIGHT, alpha, dt, colorPickerOpen);

        currentX += wColor + TOP_BTN_GAP;
        drawTopPillButton(ctx, resetText, "top_reset", currentX, barY, wReset, TOP_BTN_HEIGHT, alpha, dt, resetConfirmPending);
    }

    private void drawTopPillButton(DrawContext ctx, String label, String key, int x, int y, int w, int h, int alpha, float dt, boolean isActive) {
        boolean hovered = inRect(mouseX(), mouseY(), x, y, w, h);
        float hoverP = getHoverProgress(key, hovered || isActive, dt);

        int bgAlpha = (int) (alpha * 0.5f * 0.8f);
        int bgNormal = withAlpha(0xFF222222, bgAlpha);
        int bgHover = withAlpha(accentColor, Math.max(bgAlpha / 2, 0x40));
        int renderBg = lerpColor(bgNormal, bgHover, hoverP);

        fillRoundedRect(ctx, x, y, w, h, renderBg, h / 2);

        int textW = getMinecraftTenTextWidth(label);
        int textX = x + (w - textW) / 2;
        int textY = y + (h - 8) / 2;

        int textColor = lerpColor(colorTextWhite, accentColor, isActive ? 1f : 0f);
        drawMinecraftTenText(ctx, label, textX, textY, withAlpha(textColor, alpha), false);
    }

    private ItemStack getCategoryIcon(Category category) {
        switch (category) {
            case COMBAT:  return new ItemStack(Items.MACE);
            case DONUT:   return new ItemStack(Items.ENDER_EYE);
            case RENDER:  return new ItemStack(Items.TRIDENT);
            case PLAYER:  return new ItemStack(Items.CREEPER_HEAD);
            case QCLIENT: return new ItemStack(Items.NETHERITE_SWORD);
            default:      return null;
        }
    }

    private void drawPanel(DrawContext ctx, Category category, int x, int y, int alpha, boolean collapsed) {
        int contentHeight = collapsed ? 0 : computeCategoryHeight(category);
        int panelHeight = HEADER_HEIGHT + contentHeight + 4;

        int panelAlpha = (int) (alpha * 0.8f * 0.8f);
        fillRoundedRect(ctx, x, y, PANEL_WIDTH, panelHeight, withAlpha(colorBg, panelAlpha), 5);

        fillRoundedRect(ctx, x, y, PANEL_WIDTH, HEADER_HEIGHT, withAlpha(colorHeader, (int)(alpha * 0.8f)), 5);

        String headerText = category.getDisplayName();
        int headerTextColor = accentColor;

        ItemStack headerIcon = getCategoryIcon(category);
        int textX = x + 8;
        if (headerIcon != null) {
            int iconSize = 16;
            int iconX = x + 4;
            int iconY = y + (HEADER_HEIGHT - iconSize) / 2;
            ctx.drawItem(headerIcon, iconX, iconY);
            textX = iconX + iconSize + 4;
        }

        drawMinecraftTenText(ctx, headerText, textX, y + 5,
                withAlpha(headerTextColor, alpha), false);

        if (!collapsed) {
            drawModules(ctx, category, x, y + HEADER_HEIGHT + 2, alpha);
        }
    }

    private List<Module> getSearchModules() {
        if (searchQuery.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return moduleManager.search(searchQuery).stream()
                .filter(m -> !m.isHiddenFromGui())
                .toList();
    }

    private void drawSearchPanel(DrawContext ctx, int x, int y, int alpha, boolean collapsed, float dt) {
        List<Module> matched = getSearchModules();
        int contentHeight = 0;

        if (!collapsed) {
            contentHeight += ROW_HEIGHT + 4;
            for (Module m : matched) {
                contentHeight += ROW_HEIGHT + expandedBlockHeight(m);
            }
        }
        int panelHeight = HEADER_HEIGHT + contentHeight + 4;

        int panelAlpha = (int) (alpha * 0.8f * 0.8f);
        fillRoundedRect(ctx, x, y, PANEL_WIDTH, panelHeight, withAlpha(colorBg, panelAlpha), 5);
        fillRoundedRect(ctx, x, y, PANEL_WIDTH, HEADER_HEIGHT, withAlpha(colorHeader, (int)(alpha * 0.8f)), 5);

        String headerText = "Search";
        int headerTextColor = accentColor;

        int searchIconSize = 16;
        int searchIconX = x + 4;
        int searchIconY = y + (HEADER_HEIGHT - searchIconSize) / 2;
        ctx.drawItem(new ItemStack(Items.SPYGLASS), searchIconX, searchIconY);

        drawMinecraftTenText(ctx, headerText, searchIconX + searchIconSize + 4, y + 5,
                withAlpha(headerTextColor, alpha), false);

        if (!collapsed) {
            int rowY = y + HEADER_HEIGHT + 2;

            boolean inputHovered = inRect(mouseX(), mouseY(), x + 4, rowY, PANEL_WIDTH - 8, ROW_HEIGHT);
            int inputBg = searchFieldFocused ? withAlpha(accentColor, (int)(0x30 * 0.8f)) : withAlpha(0xFF1B1B1E, (int)(0x50 * 0.8f));
            fillRoundedRect(ctx, x + 4, rowY, PANEL_WIDTH - 8, ROW_HEIGHT, inputBg, ROW_HEIGHT / 2);

            String displayQuery = searchQuery.isEmpty() && !searchFieldFocused ? "Type..." : searchQuery;
            int queryColor = searchQuery.isEmpty() && !searchFieldFocused ? COLOR_TEXT_GRAY : colorTextWhite;

            ctx.enableScissor(x + 8, rowY, x + PANEL_WIDTH - 8, rowY + ROW_HEIGHT);
            drawCustomFontText(ctx, displayQuery, x + 12, rowY + 5, withAlpha(queryColor, alpha), false);
            if (searchFieldFocused) {
                int textW = getDefaultFontTextWidth(displayQuery);
                int cursorX = x + 12 + textW;
                ctx.fill(cursorX, rowY + 4, cursorX + 1, rowY + ROW_HEIGHT - 4, withAlpha(accentColor, alpha));
            }
            ctx.disableScissor();

            rowY += ROW_HEIGHT + 4;

            for (Module m : matched) {
                rowY = drawModuleBlock(ctx, m, x, rowY, alpha, dt);
            }
        }
    }

    private int computeCategoryHeight(Category category) {
        int h = 0;
        for (Module m : moduleManager.getByCategory(category)) {
            if (m.isHiddenFromGui()) continue;
            h += ROW_HEIGHT + expandedBlockHeight(m);
        }
        if (category == Category.QCLIENT) {
            h += NORMAL_ROW_HEIGHT;
        }
        return h;
    }

    private int expandedBlockHeight(Module m) {
        float anim = expandAnim.getOrDefault(m, expandedModules.contains(m) ? 1f : 0f);
        if (anim <= 0.001f) return 0;
        return Math.round(computeInlineSettingsHeight(m) * anim);
    }

    private void drawModules(DrawContext ctx, Category category, int x, int y, int alpha) {
        int rowY = y;
        long now = System.currentTimeMillis();
        float dt = Math.min((now - lastFrameTime) / 1000f, 0.05f);

        for (Module m : moduleManager.getByCategory(category)) {
            if (m.isHiddenFromGui()) continue;
            rowY = drawModuleBlock(ctx, m, x, rowY, alpha, dt);
        }

        if (category == Category.QCLIENT) {
            drawMenuKeybindRow(ctx, x, rowY, alpha, dt);
        }
    }

    private void drawMenuKeybindRow(DrawContext ctx, int x, int y, int alpha, float dt) {
        String keyName = Module.getKeyName(guiManager.getMenuKey());
        boolean isWaiting = menuKeybindWaiting;
        String displayText = isWaiting ? "Press any key..." : ("Menu Bind: " + keyName);
        int color = isWaiting ? accentColor : colorTextWhite;
        boolean hovered = inRect(mouseX(), mouseY(), x, y, PANEL_WIDTH, NORMAL_ROW_HEIGHT);
        float curHover = getHoverProgress("menu_keybind", hovered, dt);

        if (curHover > 0) {
            fillRoundedRect(ctx, x, y, PANEL_WIDTH, NORMAL_ROW_HEIGHT, withAlpha(0xFFFFFFFF, (int) (12 * curHover * (alpha / 255f) * 0.8f)), NORMAL_ROW_HEIGHT / 2);
        }

        drawCustomFontText(ctx, displayText, x + 8, y + 4, withAlpha(color, alpha), false);

        if (hovered) {
            activeTooltip = "Click to change the key that opens the menu. Press ESC to cancel.";
        }
    }

    private int drawModuleBlock(DrawContext ctx, Module m, int x, int y, int alpha, float dt) {
        drawModuleRow(ctx, m, x, y, alpha, dt);
        int rowBottom = y + ROW_HEIGHT;

        float anim = expandAnim.getOrDefault(m, expandedModules.contains(m) ? 1f : 0f);
        if (anim <= 0.001f) return rowBottom;

        int fullH = computeInlineSettingsHeight(m);
        int animH = Math.round(fullH * anim);

        int blockX = x + SETTINGS_INDENT;
        int blockW = PANEL_WIDTH - SETTINGS_INDENT * 2;

        fillRoundedRect(ctx, blockX, rowBottom, blockW, animH, withAlpha(colorSettingsBg, (int)(alpha * 0.8f)), 5);

        if (anim > 0.6f) {
            int rowY = rowBottom + SETTINGS_ROW_PAD_TOP;
            for (Setting<?> s : m.getSettings()) {
                int rh = settingsRowHeight(s);
                drawSettingRow(ctx, m, s, blockX, rowY, rh, alpha, blockW, dt);
                rowY += rh;
            }
            drawKeybindRow(ctx, m, blockX, rowY, alpha, blockW, dt);
        }

        return rowBottom + animH;
    }

    private void drawModuleRow(DrawContext ctx, Module m, int x, int rowY, int alpha, float dt) {
        boolean hovered = inRect(mouseX(), mouseY(), x + 4, rowY, PANEL_WIDTH - 8, ROW_HEIGHT);
        float curHover = getHoverProgress(m, hovered, dt);
        float toggledT = toggleAnim.getOrDefault(m, m.isEnabled() ? 1f : 0f);

        if (hovered && m.getDescription() != null && !m.getDescription().isEmpty()) {
            activeTooltip = m.getDescription();
        }

        int hoverBgColor = withAlpha(0xFFFFFFFF, (int) (12 * curHover * (alpha / 255f) * 0.8f));
        if (curHover > 0) {
            fillRoundedRect(ctx, x + 4, rowY, PANEL_WIDTH - 8, ROW_HEIGHT, hoverBgColor, 3);
        }

        if (toggledT > 0.05f) {
            int barAlpha = (int) (alpha * toggledT);
            int barColor = withAlpha(accentColor, barAlpha);
            ctx.fill(x + 4, rowY, x + 6, rowY + ROW_HEIGHT, barColor);
        }

        int textColor = lerpColor(COLOR_TEXT_GRAY, accentColor, toggledT);
        if (hovered) textColor = lerpColor(textColor, 0xFFFFFFFF, 0.3f);
        drawCustomFontText(ctx, m.getName(), x + 10, rowY + 5, withAlpha(textColor, alpha), false);

        int pillW = 20;
        int pillH = 10;
        int pillX = x + PANEL_WIDTH - pillW - 8;
        int pillY = rowY + (ROW_HEIGHT - pillH) / 2;
        drawPillSwitch(ctx, pillX, pillY, pillW, pillH, toggledT, alpha);
    }

    private void drawConfigureMenu(DrawContext ctx, int alpha) {
        if (currentConfigureModule == null) return;

        String[] names = getBlockNames(currentConfigureModule);
        boolean[] enabled = getBlockEnabled(currentConfigureModule);
        int[] colors = getBlockColor(currentConfigureModule);
        ItemStack[] icons = getBlockIcons(currentConfigureModule);

        if (names == null || enabled == null || colors == null) {
            currentConfigureModule = null;
            return;
        }

        // Per-row independent color swatches (rather than one shared "global
        // color" for the whole module) - StorageEsp has many distinct
        // container types, and PearlPredict has two intentionally distinct
        // colors (self vs. other players) that shouldn't get merged into one.
        boolean isStorage = currentConfigureModule instanceof StorageEspModule
                || currentConfigureModule instanceof PearlPredictModule;

        ctx.fill(0, 0, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight(), withAlpha(0x000000, (int)(160 * 0.8f)));
        int w = CONFIGURE_MENU_W, h = CONFIGURE_MENU_H;
        int x = (client.getWindow().getScaledWidth() - w) / 2;
        int y = (client.getWindow().getScaledHeight() - h) / 2;
        int bgAlpha = (int) (alpha * 0.8f * 0.8f);
        fillRoundedRect(ctx, x, y, w, h, withAlpha(colorBg, bgAlpha), 20);

        String title = "Block Configuration";
        int titleW = getDefaultFontTextWidth(title);
        drawCustomFontText(ctx, title, x + (w - titleW) / 2, y + 9, colorTextWhite, false);
        int sepY = y + CONFIGURE_TITLE_H;
        ctx.fill(x + CONFIGURE_PAD, sepY, x + w - CONFIGURE_PAD, sepY + 1, withAlpha(0x40FFFFFF, (int)(alpha * 0.8f)));

        int searchY = sepY + 8;
        int searchW = w - CONFIGURE_PAD * 2;
        int searchBg = configureSearchFocused ? withAlpha(accentColor, (int)(0x30 * 0.8f)) : withAlpha(0xFF1B1B1E, (int)(0x50 * 0.8f));
        fillRoundedRect(ctx, x + CONFIGURE_PAD, searchY, searchW, 20, searchBg, 10);

        String displaySearch = configureSearchQuery.isEmpty() && !configureSearchFocused ? "Search blocks..." : configureSearchQuery;
        int searchColor = configureSearchQuery.isEmpty() && !configureSearchFocused ? COLOR_TEXT_GRAY : colorTextWhite;
        drawCustomFontText(ctx, displaySearch, x + CONFIGURE_PAD + 8, searchY + 6, withAlpha(searchColor, alpha), false);
        if (configureSearchFocused) {
            int textW = getDefaultFontTextWidth(configureSearchQuery);
            int cursorX = x + CONFIGURE_PAD + 8 + textW;
            ctx.fill(cursorX, searchY + 4, cursorX + 1, searchY + 16, withAlpha(accentColor, alpha));
        }

        List<Integer> filteredIndices = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            if (configureSearchQuery.isEmpty() || names[i].toLowerCase().contains(configureSearchQuery.toLowerCase())) {
                filteredIndices.add(i);
            }
        }

        List<Integer> disabledIndices = new ArrayList<>();
        List<Integer> enabledIndices = new ArrayList<>();
        for (int idx : filteredIndices) {
            if (enabled[idx]) enabledIndices.add(idx);
            else disabledIndices.add(idx);
        }

        int contentY = searchY + 28;
        int listBottom = y + h - CONFIGURE_PAD - CONFIGURE_BTN_H - 10;

        if (!isStorage) {
            int globalY = contentY;
            int globalW = w - CONFIGURE_PAD * 2;
            fillRoundedRect(ctx, x + CONFIGURE_PAD, globalY, globalW, CONFIGURE_ROW_H, withAlpha(0xFF121214, (int)(alpha * 0.8f)), 8);
            drawCustomFontText(ctx, "Global Color", x + CONFIGURE_PAD + 8, globalY + 8, withAlpha(colorTextWhite, alpha), false);

            int gBoxSize = 14;
            int gColorX = x + w - CONFIGURE_PAD - gBoxSize - 8;
            int gColorY = globalY + (CONFIGURE_ROW_H - gBoxSize) / 2;
            fillRoundedRect(ctx, gColorX, gColorY, gBoxSize, gBoxSize, withAlpha(colors[0], alpha), 3);
            if (inRect(mouseX(), mouseY(), gColorX, gColorY, gBoxSize, gBoxSize)) {
                fillRoundedRect(ctx, gColorX - 1, gColorY - 1, gBoxSize + 2, gBoxSize + 2, withAlpha(0xFFFFFFFF, alpha), 4);
                activeTooltip = "Click to change global ESP color";
            }
            contentY += CONFIGURE_ROW_H + CONFIGURE_ROW_GAP;
        }

        int listH = listBottom - contentY;
        int totalRowH = CONFIGURE_ROW_H + CONFIGURE_ROW_GAP;
        int rows = Math.max(disabledIndices.size(), enabledIndices.size());
        int maxScroll = Math.max(0, rows * totalRowH - listH);
        if (configureScrollOffset < 0) configureScrollOffset = 0;
        if (configureScrollOffset > maxScroll) configureScrollOffset = maxScroll;

        boolean hasBoth = !disabledIndices.isEmpty() && !enabledIndices.isEmpty();
        int colGap = hasBoth ? 12 : 0;
        int colW = hasBoth ? (w - CONFIGURE_PAD * 2 - colGap) / 2 : w - CONFIGURE_PAD * 2;
        int leftX = x + CONFIGURE_PAD;
        int rightX = leftX + colW + colGap;

        ctx.enableScissor(x + CONFIGURE_PAD, contentY, x + w - CONFIGURE_PAD, listBottom);

        for (int i = 0; i < rows; i++) {
            int ry = contentY + (i * totalRowH) - configureScrollOffset;
            if (ry + CONFIGURE_ROW_H < contentY || ry > listBottom) continue;

            if (i < disabledIndices.size()) {
                int idx = disabledIndices.get(i);
                drawConfigureRow(ctx, leftX, ry, colW, idx, names[idx], false, colors[idx], alpha, icons != null ? icons[idx] : null, isStorage);
            }
            if (hasBoth && i < enabledIndices.size()) {
                int idx = enabledIndices.get(i);
                drawConfigureRow(ctx, rightX, ry, colW, idx, names[idx], true, colors[idx], alpha, icons != null ? icons[idx] : null, isStorage);
            }
            if (!hasBoth && i < enabledIndices.size()) {
                int idx = enabledIndices.get(i);
                drawConfigureRow(ctx, leftX, ry, colW, idx, names[idx], true, colors[idx], alpha, icons != null ? icons[idx] : null, isStorage);
            }
        }

        ctx.disableScissor();

        if (maxScroll > 0) {
            int scrollbarX = x + w - CONFIGURE_PAD - 4;
            int knobH = Math.max(20, (int)((float)listH / (rows * totalRowH) * listH));
            int knobY = contentY + (int)((float)configureScrollOffset / maxScroll * (listH - knobH));
            ctx.fill(scrollbarX, contentY, scrollbarX + 2, contentY + listH, withAlpha(0xFF333333, alpha));
            ctx.fill(scrollbarX, knobY, scrollbarX + 2, knobY + knobH, withAlpha(0xFFAAAAAA, alpha));
        }

        int btnY = y + h - CONFIGURE_PAD - CONFIGURE_BTN_H;
        int closeX = x + w - CONFIGURE_PAD - 80;
        boolean closeHov = inRect(mouseX(), mouseY(), closeX, btnY, 80, CONFIGURE_BTN_H);
        fillRoundedRect(ctx, closeX, btnY, 80, CONFIGURE_BTN_H, withAlpha(closeHov ? lerpColor(accentColor, 0xFFFFFFFF, 0.15f) : accentColor, alpha), CONFIGURE_BTN_H / 2);
        String closeLabel = "Save & Close";
        int closeLabelW = getDefaultFontTextWidth(closeLabel);
        drawCustomFontText(ctx, closeLabel, closeX + (80 - closeLabelW) / 2, btnY + 6, 0xFF14101A, false);
    }

    private void drawConfigureRow(DrawContext ctx, int x, int y, int w, int index, String name, boolean isEnabled, int color, int alpha, ItemStack icon, boolean showColorSwatch) {
        fillRoundedRect(ctx, x, y, w, CONFIGURE_ROW_H, withAlpha(0xFF121214, (int)(alpha * 0.8f)), 8);

        int iconSize = 16;
        int iconX = x + 8;
        int iconY = y + (CONFIGURE_ROW_H - iconSize) / 2;
        if (icon != null) {
            ctx.drawItem(icon, iconX, iconY);
        }

        int textX = iconX + (icon != null ? iconSize + 8 : 0);
        drawCustomFontText(ctx, name, textX, y + 8, withAlpha(isEnabled ? colorTextWhite : COLOR_TEXT_GRAY, alpha), false);

        int boxSize = 10;
        int toggleX = x + w - boxSize - 8;
        int toggleY = y + (CONFIGURE_ROW_H - boxSize) / 2;

        if (showColorSwatch) {
            int colorX = toggleX - 12 - 6;
            int colorY = y + (CONFIGURE_ROW_H - 12) / 2;
            fillRoundedRect(ctx, colorX, colorY, 12, 12, withAlpha(color, alpha), 3);
            if (inRect(mouseX(), mouseY(), colorX, colorY, 12, 12)) {
                fillRoundedRect(ctx, colorX - 1, colorY - 1, 14, 14, withAlpha(0xFFFFFFFF, alpha), 4);
                activeTooltip = "Click to change color";
            }
        }

        int boxBg = withAlpha(0xFF1E1E22, alpha);
        int borderCol = isEnabled ? withAlpha(accentColor, alpha) : withAlpha(0xFF44444A, alpha);
        ctx.fill(toggleX, toggleY, toggleX + boxSize, toggleY + boxSize, boxBg);
        ctx.fill(toggleX, toggleY, toggleX + boxSize, toggleY + 1, borderCol);
        ctx.fill(toggleX, toggleY + boxSize - 1, toggleX + boxSize, toggleY + boxSize, borderCol);
        ctx.fill(toggleX, toggleY, toggleX + 1, toggleY + boxSize, borderCol);
        ctx.fill(toggleX + boxSize - 1, toggleY, toggleX + boxSize, toggleY + boxSize, borderCol);
        if (isEnabled) ctx.fill(toggleX + 2, toggleY + 2, toggleX + boxSize - 2, toggleY + boxSize - 2, withAlpha(accentColor, alpha));
    }

    private void openColorPicker() {
        editingBlockColor = false;
        blockColorIndex = -1;
        colorSettingTarget = null;
        pickerOriginalColor = accentColor;
        float[] hsv = rgbToHsv(accentColor);
        pickerHue = hsv[0]; pickerSat = hsv[1]; pickerVal = hsv[2];
        pickerRainbow = guiManager.isRainbow();
        colorPickerOpen = true;
    }

    private void openColorPicker(ColorSetting setting) {
        editingBlockColor = false;
        blockColorIndex = -1;
        colorSettingTarget = setting;
        int col = setting.isRainbow()
                ? GuiManager.getRainbowColor(System.currentTimeMillis()) | 0xFF000000
                : setting.getRGB() | 0xFF000000;
        pickerOriginalColor = col;
        float[] hsv = rgbToHsv(col);
        pickerHue = hsv[0]; pickerSat = hsv[1]; pickerVal = hsv[2];
        pickerRainbow = false;
        colorPickerOpen = true;
    }

    private void openBlockColorPicker(int index, int currentColor) {
        editingBlockColor = true;
        blockColorIndex = index;
        pickerOriginalColor = currentColor;
        float[] hsv = rgbToHsv(currentColor);
        pickerHue = hsv[0]; pickerSat = hsv[1]; pickerVal = hsv[2];
        colorPickerOpen = true;
    }

    private static final class PickerLayout {
        int px, py, headerH;
        int svX, svY;
        int hueX, hueY, hueW, hueH;
        int rgbX, rgbY, rgbW, rgbH;
        int btnY, btnW, btnH, cancelX, okX;
    }

    private PickerLayout computePickerLayout() {
        PickerLayout l = new PickerLayout();
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();
        l.px = (w - PICKER_W) / 2;
        l.py = (h - PICKER_H) / 2;
        l.headerH = 26;

        l.svX = l.px + 18;
        l.svY = l.py + l.headerH + 10;

        l.hueX = l.svX + PICKER_SV_SIZE + 14;
        l.hueY = l.svY;
        l.hueW = 14;
        l.hueH = PICKER_SV_SIZE;

        l.btnH = 22;
        l.btnW = 56;
        l.btnY = l.py + PICKER_H - l.btnH - 14;
        l.cancelX = l.px + 14;
        l.okX = l.px + PICKER_W - l.btnW - 14;
        l.rgbX = l.cancelX + l.btnW + 8;
        l.rgbY = l.btnY;
        l.rgbW = l.okX - l.rgbX - 8;
        l.rgbH = l.btnH;
        return l;
    }

    private void drawColorPicker(DrawContext ctx, int alpha) {
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();

        ctx.fill(0, 0, w, h, withAlpha(0x000000, (int)(160 * 0.8f)));

        PickerLayout l = computePickerLayout();
        int px = l.px, py = l.py;

        int bgAlpha = (int) (alpha * 0.8f * 0.8f);
        fillRoundedRect(ctx, px, py, PICKER_W, PICKER_H, withAlpha(colorBg, bgAlpha), 20);

        String title = colorSettingTarget != null ? "Color"
                : editingBlockColor ? "Block Color" : "Color Picker";
        int titleW = getDefaultFontTextWidth(title);
        drawCustomFontText(ctx, title, px + (PICKER_W - titleW) / 2, py + 9, colorTextWhite, false);

        int sepY = py + l.headerH;
        ctx.fill(px + 14, sepY, px + PICKER_W - 14, sepY + 1, withAlpha(0x40FFFFFF, (int)(alpha * 0.8f)));

        int svX = l.svX, svY = l.svY;
        for (int col = 0; col < PICKER_SV_SIZE; col += 2) {
            float s = col / (float) PICKER_SV_SIZE;
            int topColor = hsvToRgb(pickerHue, s, 1f);
            ctx.fillGradient(svX + col, svY, svX + col + 2, svY + PICKER_SV_SIZE, withAlpha(topColor, alpha), withAlpha(0xFF000000, alpha));
        }
        int markX = svX + Math.round(pickerSat * PICKER_SV_SIZE);
        int markY = svY + Math.round((1f - pickerVal) * PICKER_SV_SIZE);
        drawPickerMarker(ctx, markX, markY, alpha);

        int hueX = l.hueX, hueY = l.hueY, hueW = l.hueW, hueH = l.hueH;
        int[] stops = {0, 60, 120, 180, 240, 300, 360};
        int segH = hueH / (stops.length - 1);
        for (int i = 0; i < stops.length - 1; i++) {
            int c1 = hsvToRgb(stops[i], 1f, 1f);
            int c2 = hsvToRgb(stops[i + 1], 1f, 1f);
            int y1 = hueY + i * segH;
            int y2 = (i == stops.length - 2) ? hueY + hueH : y1 + segH;
            ctx.fillGradient(hueX, y1, hueX + hueW, y2, withAlpha(c1, alpha), withAlpha(c2, alpha));
        }

        int hueMarkY = hueY + Math.round((pickerHue / 360f) * hueH);
        ctx.fill(hueX - 3, hueMarkY - 2, hueX + hueW + 3, hueMarkY + 2, withAlpha(0xFF000000, Math.min(alpha, 180)));
        ctx.fill(hueX - 2, hueMarkY - 1, hueX + hueW + 2, hueMarkY + 1, withAlpha(0xFFFFFFFF, alpha));

        boolean cancelHov = inRect(mouseX(), mouseY(), l.cancelX, l.btnY, l.btnW, l.btnH);
        boolean okHov = inRect(mouseX(), mouseY(), l.okX, l.btnY, l.btnW, l.btnH);

        if (colorSettingTarget == null && !editingBlockColor) {
            boolean rgbHov = inRect(mouseX(), mouseY(), l.rgbX, l.btnY, l.rgbW, l.btnH);
            int rgbBg = pickerRainbow
                    ? (rgbHov ? lerpColor(accentColor, 0xFFFFFFFF, 0.15f) : accentColor)
                    : (rgbHov ? lerpColor(MACRO_CANCEL_BG, 0xFFFFFFFF, 0.15f) : MACRO_CANCEL_BG);
            fillRoundedRect(ctx, l.rgbX, l.btnY, l.rgbW, l.btnH, withAlpha(rgbBg, alpha), l.btnH / 2);
            String rgbLabel = "RGB";
            int rgbLabelW = getMinecraftTenTextWidth(rgbLabel);
            drawMinecraftTenText(ctx, rgbLabel, l.rgbX + (l.rgbW - rgbLabelW) / 2, l.btnY + 6,
                    pickerRainbow ? 0xFF14101A : colorTextWhite, false);
        }

        fillRoundedRect(ctx, l.cancelX, l.btnY, l.btnW, l.btnH,
                withAlpha(cancelHov ? lerpColor(MACRO_CANCEL_BG, 0xFFFFFFFF, 0.15f) : MACRO_CANCEL_BG, alpha), l.btnH / 2);
        String cancelLabel = "Cancel";
        int cancelLabelW = getMinecraftTenTextWidth(cancelLabel);
        drawMinecraftTenText(ctx, cancelLabel, l.cancelX + (l.btnW - cancelLabelW) / 2, l.btnY + 6, colorTextWhite, false);

        fillRoundedRect(ctx, l.okX, l.btnY, l.btnW, l.btnH,
                withAlpha(okHov ? lerpColor(accentColor, 0xFFFFFFFF, 0.15f) : accentColor, alpha), l.btnH / 2);
        String okLabel = "OK";
        int okLabelW = getMinecraftTenTextWidth(okLabel);
        drawMinecraftTenText(ctx, okLabel, l.okX + (l.btnW - okLabelW) / 2, l.btnY + 6, 0xFF14101A, false);
    }

    private void drawPickerMarker(DrawContext ctx, int x, int y, int alpha) {
        ctx.fill(x - 5, y - 5, x + 5, y + 5, withAlpha(0xFF000000, Math.min(alpha, 200)));
        ctx.fill(x - 3, y - 3, x + 3, y + 3, withAlpha(0xFFFFFFFF, alpha));
    }

    private int[] macroColumns(int contentX, int contentW) {
        int msgX = contentX;
        int msgW = contentW - MACRO_KEY_W - MACRO_DEL_SIZE - 2 * MACRO_COL_GAP;
        int keyX = msgX + msgW + MACRO_COL_GAP;
        int delX = keyX + MACRO_KEY_W + MACRO_COL_GAP;
        return new int[]{msgX, msgW, keyX, delX};
    }

    private void drawMacroMenu(DrawContext ctx, int alpha) {
        ctx.fill(0, 0, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight(),
                withAlpha(0x000000, (int)(160 * 0.8f)));

        int w = MACRO_MENU_W, h = MACRO_MENU_H;
        int x = (client.getWindow().getScaledWidth() - w) / 2;
        int y = (client.getWindow().getScaledHeight() - h) / 2;

        int bgAlpha = (int) (alpha * 0.8f * 0.8f);
        fillRoundedRect(ctx, x, y, w, h, withAlpha(colorBg, bgAlpha), 20);

        int contentX = x + MACRO_PAD;
        int contentW = w - MACRO_PAD * 2;

        String title = "Chat Macros";
        int titleW = getDefaultFontTextWidth(title);
        drawCustomFontText(ctx, title, x + (w - titleW) / 2, y + 9, colorTextWhite, false);

        int sepY = y + MACRO_TITLE_H;
        ctx.fill(x + MACRO_PAD, sepY, x + w - MACRO_PAD, sepY + 1, withAlpha(0x40FFFFFF, (int)(alpha * 0.8f)));

        int[] cols = macroColumns(contentX, contentW);
        int msgX = cols[0], msgW = cols[1], keyX = cols[2], delX = cols[3];

        int headerY = sepY + 8;
        drawCustomFontText(ctx, "Message", msgX + 2, headerY, withAlpha(COLOR_TEXT_GRAY, alpha), false);
        drawCustomFontText(ctx, "Keybind", keyX + 2, headerY, withAlpha(COLOR_TEXT_GRAY, alpha), false);

        int listTop = headerY + MACRO_COL_HEADER_H;
        int listBottom = y + h - MACRO_PAD - MACRO_BTN_H - 10;

        int rowY = listTop;
        if (macros.isEmpty()) {
            drawCustomFontText(ctx, "No macros yet", msgX, rowY + 4, withAlpha(COLOR_TEXT_GRAY, alpha), false);
        } else {
            for (Macro macro : macros) {
                if (rowY + MACRO_ROW_H > listBottom) break;

                boolean msgHover = inRect(mouseX(), mouseY(), msgX, rowY, msgW, MACRO_ROW_H);
                int msgBgColor = (macroMessageEditTarget == macro && macroMessageEditActive)
                        ? lerpColor(MACRO_BOX_BG, accentColor, 0.12f)
                        : MACRO_BOX_BG;
                fillRoundedRect(ctx, msgX, rowY, msgW, MACRO_ROW_H, withAlpha(msgBgColor, (int)(alpha * 0.8f)), MACRO_ROW_H / 2);

                String displayMsg = macro.message.isEmpty() ? "" : macro.message;
                if (macroMessageEditTarget == macro && macroMessageEditActive) {
                    displayMsg = macroEditBuffer.toString();
                }
                int msgColor = (macroMessageEditTarget == macro) ? accentColor : colorTextWhite;
                drawCustomFontText(ctx, displayMsg, msgX + 8, rowY + 6, withAlpha(msgColor, alpha), false);
                if (macroMessageEditTarget == macro && macroMessageEditActive) {
                    int cursorX = msgX + 8 + getDefaultFontTextWidth(displayMsg);
                    ctx.fill(cursorX, rowY + 4, cursorX + 1, rowY + MACRO_ROW_H - 4, withAlpha(accentColor, alpha));
                }

                boolean keyHover = inRect(mouseX(), mouseY(), keyX, rowY, MACRO_KEY_W, MACRO_ROW_H);
                boolean keyWaiting = macroWaitingForKey && macroKeybindTarget == macro;
                int keyBgColor = keyWaiting ? accentColor
                        : keyHover ? lerpColor(MACRO_KEY_BG, 0xFFFFFFFF, 0.10f)
                        : MACRO_KEY_BG;
                int finalKeyBgAlpha = keyWaiting ? (alpha / 2) : alpha;
                fillRoundedRect(ctx, keyX, rowY, MACRO_KEY_W, MACRO_ROW_H, withAlpha(keyBgColor, (int)(finalKeyBgAlpha * 0.8f)), MACRO_ROW_H / 2);
                String keyName = macro.getKeybindName();
                if (keyWaiting) keyName = "...";
                int keyTextW = getDefaultFontTextWidth(keyName);
                drawCustomFontText(ctx, keyName, keyX + (MACRO_KEY_W - keyTextW) / 2, rowY + 6,
                        withAlpha(colorTextWhite, alpha), false);

                boolean delHover = inRect(mouseX(), mouseY(), delX, rowY, MACRO_DEL_SIZE, MACRO_ROW_H);
                int delBgColor = delHover ? lerpColor(MACRO_DEL_BG, 0xFFFFFFFF, 0.15f) : MACRO_DEL_BG;
                fillRoundedRect(ctx, delX, rowY, MACRO_DEL_SIZE, MACRO_ROW_H,
                        withAlpha(delBgColor, alpha), MACRO_ROW_H / 2);
                int xW = getDefaultFontTextWidth("X");
                drawCustomFontText(ctx, "X", delX + (MACRO_DEL_SIZE - xW) / 2, rowY + 6,
                        withAlpha(0xFFFFFFFF, alpha), false);

                rowY += MACRO_ROW_H + MACRO_ROW_GAP;
            }
        }

        int btnY = y + h - MACRO_PAD - MACRO_BTN_H;

        int addX = contentX;
        boolean addHov = inRect(mouseX(), mouseY(), addX, btnY, MACRO_ADD_BTN_W, MACRO_BTN_H);
        fillRoundedRect(ctx, addX, btnY, MACRO_ADD_BTN_W, MACRO_BTN_H,
                withAlpha(addHov ? lerpColor(accentColor, 0xFFFFFFFF, 0.15f) : accentColor, alpha), MACRO_BTN_H / 2);
        String addLabel = "Add Macro";
        int addLabelW = getMinecraftTenTextWidth(addLabel);
        drawMinecraftTenText(ctx, addLabel, addX + (MACRO_ADD_BTN_W - addLabelW) / 2, btnY + 6, 0xFF14101A, false);

        int saveX = contentX + contentW - MACRO_SAVE_BTN_W;
        int cancelX = saveX - MACRO_BTN_GAP - MACRO_CANCEL_BTN_W;

        boolean cancelHov = inRect(mouseX(), mouseY(), cancelX, btnY, MACRO_CANCEL_BTN_W, MACRO_BTN_H);
        fillRoundedRect(ctx, cancelX, btnY, MACRO_CANCEL_BTN_W, MACRO_BTN_H,
                withAlpha(cancelHov ? lerpColor(MACRO_CANCEL_BG, 0xFFFFFFFF, 0.15f) : MACRO_CANCEL_BG, alpha), MACRO_BTN_H / 2);
        String cancelLabel = "Cancel";
        int cancelLabelW = getDefaultFontTextWidth(cancelLabel);
        drawCustomFontText(ctx, cancelLabel, cancelX + (MACRO_CANCEL_BTN_W - cancelLabelW) / 2, btnY + 6, colorTextWhite, false);

        boolean saveHov = inRect(mouseX(), mouseY(), saveX, btnY, MACRO_SAVE_BTN_W, MACRO_BTN_H);
        fillRoundedRect(ctx, saveX, btnY, MACRO_SAVE_BTN_W, MACRO_BTN_H,
                withAlpha(saveHov ? lerpColor(accentColor, 0xFFFFFFFF, 0.15f) : accentColor, alpha), MACRO_BTN_H / 2);
        String saveLabel = "Save";
        int saveLabelW = getDefaultFontTextWidth(saveLabel);
        drawCustomFontText(ctx, saveLabel, saveX + (MACRO_SAVE_BTN_W - saveLabelW) / 2, btnY + 6, 0xFF14101A, false);
    }

    private int settingsRowHeight(Setting<?> s) {
        return (s instanceof NumberSetting) ? SLIDER_ROW_HEIGHT : NORMAL_ROW_HEIGHT;
    }

    private int computeInlineSettingsHeight(Module m) {
        int h = SETTINGS_ROW_PAD_TOP;
        for (Setting<?> s : m.getSettings()) {
            h += settingsRowHeight(s);
        }
        h += NORMAL_ROW_HEIGHT;
        h += SETTINGS_ROW_PAD_BOTTOM;
        return h;
    }

    private void drawSettingRow(DrawContext ctx, Module module, Setting<?> setting, int x, int y, int height, int alpha, int width, float dt) {
        boolean hovered = inRect(mouseX(), mouseY(), x, y, width, height);
        float curHover = getHoverProgress(setting, hovered, dt);

        if (curHover > 0) {
            fillRoundedRect(ctx, x, y, width, height, withAlpha(0xFFFFFFFF, (int) (12 * curHover * (alpha / 255f) * 0.8f)), height / 2);
        }

        String settingName = toTitleCase(setting.name);
        drawCustomFontText(ctx, settingName, x + 8, y + 4, withAlpha(COLOR_TEXT_GRAY, alpha), false);

        if (setting instanceof BooleanSetting) {
            BooleanSetting bs = (BooleanSetting) setting;

            if (bs.name.equals("Color") && getBlockColor(module) != null) {
                int boxSize = 12;
                int boxX = x + width - boxSize - 8;
                int boxY = y + (height - boxSize) / 2;
                int[] colors = getBlockColor(module);
                int col = colors[0];
                fillRoundedRect(ctx, boxX, boxY, boxSize, boxSize, withAlpha(col, alpha), 3);
                if (hovered) {
                    fillRoundedRect(ctx, boxX - 1, boxY - 1, boxSize + 2, boxSize + 2, withAlpha(0xFFFFFFFF, alpha), 4);
                    activeTooltip = "Click to change color";
                }
            } else if (bs.name.equals("Configure") && getBlockNames(module) != null) {
                String btnText = "Menu";
                int textW = getDefaultFontTextWidth(btnText);
                int btnW = textW + 16;
                int btnH = 14;
                int btnX = x + width - btnW - 6;
                int btnY = y + (height - btnH) / 2;
                int btnBg = hovered ? lerpColor(accentColor, 0xFFFFFFFF, 0.15f) : accentColor;
                fillRoundedRect(ctx, btnX, btnY, btnW, btnH, withAlpha(btnBg, alpha), btnH / 2);
                drawCustomFontText(ctx, btnText, btnX + (btnW - textW) / 2, btnY + 3, 0xFF14101A, false);
            } else {
                boolean active = bs.get();
                int boxSize = 10;
                int boxX = x + width - boxSize - 8;
                int boxY = y + (height - boxSize) / 2;
                int boxBg = withAlpha(0xFF1E1E22, alpha);
                int borderCol = active ? withAlpha(accentColor, alpha) : withAlpha(0xFF44444A, alpha);
                ctx.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, boxBg);
                ctx.fill(boxX, boxY, boxX + boxSize, boxY + 1, borderCol);
                ctx.fill(boxX, boxY + boxSize - 1, boxX + boxSize, boxY + boxSize, borderCol);
                ctx.fill(boxX, boxY, boxX + 1, boxY + boxSize, borderCol);
                ctx.fill(boxX + boxSize - 1, boxY, boxX + boxSize, boxY + boxSize, borderCol);
                if (active) ctx.fill(boxX + 2, boxY + 2, boxX + boxSize - 2, boxY + boxSize - 2, withAlpha(accentColor, alpha));
            }
        } else if (setting instanceof StringSetting) {
            boolean editingThis = stringSettingEditActive && stringSettingEditTarget == setting;
            String rawVal = editingThis ? stringSettingEditBuffer.toString() : setting.get().toString();
            String displayText = editingThis ? rawVal + "_" : rawVal;

            int textW = getDefaultFontTextWidth(displayText);
            int boxW = Math.max(textW + 12, 40);
            int boxH = 12;
            int boxX = x + width - boxW - 6;
            int boxY = y + (height - boxH) / 2;

            int bg = editingThis ? withAlpha(accentColor, alpha) : withAlpha(0xFF1B1B1E, alpha);
            int txtCol = editingThis ? withAlpha(0xFF14101A, alpha) : withAlpha(accentColor, alpha);

            fillRoundedRect(ctx, boxX, boxY, boxW, boxH, bg, boxH / 2);
            drawCustomFontText(ctx, displayText, boxX + 6, boxY + 2, txtCol, false);

            if (hovered && !editingThis) {
                activeTooltip = "Click to edit. Press Enter to save, Escape to cancel.";
            }

        } else if (setting.get() instanceof String || setting.get() instanceof Enum) {
            String modeText = toTitleCase(setting.get().toString()) + " >";
            int textW = getDefaultFontTextWidth(modeText);
            int MathW = textW + 12;
            int MathH = 12;
            int MathX = x + width - MathW - 6;
            int MathY = y + (height - MathH) / 2;

            fillRoundedRect(ctx, MathX, MathY, MathW, MathH, withAlpha(0xFF1B1B1E, alpha), MathH / 2);
            drawCustomFontText(ctx, modeText, MathX + 6, MathY + 2, withAlpha(accentColor, alpha), false);

        } else if (setting instanceof ColorSetting) {
            ColorSetting cs = (ColorSetting) setting;
            int boxSize = 12;
            int boxX = x + width - boxSize - 8;
            int boxY = y + (height - boxSize) / 2;
            int col = cs.isRainbow()
                    ? GuiManager.getRainbowColor(System.currentTimeMillis()) | 0xFF000000
                    : cs.getRGB() | 0xFF000000;
            fillRoundedRect(ctx, boxX, boxY, boxSize, boxSize, withAlpha(col, alpha), 3);
            if (hovered) {
                fillRoundedRect(ctx, boxX - 1, boxY - 1, boxSize + 2, boxSize + 2, withAlpha(0xFFFFFFFF, alpha), 4);
                activeTooltip = cs.isRainbow() ? "Rainbow active. Click to change." : "Click to change color";
            }

        } else if (setting instanceof NumberSetting) {
            NumberSetting ns = (NumberSetting) setting;
            String valStr = String.format("%.1f", ns.get().doubleValue());
            int valW = getDefaultFontTextWidth(valStr);
            drawCustomFontText(ctx, valStr, x + width - valW - 8, y + 4, withAlpha(accentColor, alpha), false);

            int trackX = x + 8;
            int trackW = width - valW - 26;
            int trackY = y + 14;
            int trackH = 4;

            double progress = (ns.get().doubleValue() - ns.getMin()) / (ns.getMax() - ns.getMin());
            progress = Math.max(0, Math.min(1, progress));

            fillRoundedRect(ctx, trackX, trackY, trackW, trackH, withAlpha(0xFF333338, (int)(alpha * 0.8f)), trackH / 2);
            int progressW = (int) (trackW * progress);
            if (progressW > 0) {
                fillRoundedRect(ctx, trackX, trackY, progressW, trackH, withAlpha(accentColor, alpha), trackH / 2);
            }
            int handleX = trackX + progressW;
            ctx.fill(handleX - 2, trackY - 2, handleX + 2, trackY + trackH + 2, withAlpha(0xFFFFFFFF, alpha));
        }
    }

    private void drawKeybindRow(DrawContext ctx, Module module, int x, int y, int alpha, int width, float dt) {
        String keybindName = module.getKeybindName();
        boolean isWaiting = (keybindTarget == module && waitingForKey);
        String displayText = isWaiting ? "Press any key..." : ("Keybind: " + keybindName);
        int color = isWaiting ? accentColor : colorTextWhite;
        boolean hovered = inRect(mouseX(), mouseY(), x, y, width, NORMAL_ROW_HEIGHT);
        float curHover = getHoverProgress(module.getName() + "_keybind", hovered, dt);

        if (curHover > 0) {
            fillRoundedRect(ctx, x, y, width, NORMAL_ROW_HEIGHT, withAlpha(0xFFFFFFFF, (int) (12 * curHover * (alpha / 255f) * 0.8f)), NORMAL_ROW_HEIGHT / 2);
        }

        drawCustomFontText(ctx, displayText, x + 8, y + 4, withAlpha(color, alpha), false);

        if (hovered) {
            activeTooltip = "Click to set a keybind. Press ESC to clear.";
        }
    }

    private void drawTooltip(DrawContext ctx, String text) {
        int x = tooltipX;
        int y = tooltipY;
        int width = getDefaultFontTextWidth(text) + 16;

        if (x + width > this.width) x = this.width - width - 2;
        if (y + 16 > this.height) y = this.height - 18;

        fillRoundedRect(ctx, x, y, width, 18, withAlpha(colorTooltipBg, (int)(255 * 0.8f)), 18);
        drawCustomFontText(ctx, text, x + 8, y + 5, colorTextWhite, false);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastClickTime < CLICK_COOLDOWN_MS) return true;

        int mx = (int) mouseX;
        int my = (int) mouseY;

        if (colorPickerOpen) {
            lastClickTime = currentTime;
            handleColorPickerClick(mx, my, button);
            return true;
        }

        if (macroMenuOpen) {
            lastClickTime = currentTime;
            handleMacroMenuClick(mx, my, button);
            return true;
        }

        if (currentConfigureModule != null) {
            lastClickTime = currentTime;
            handleConfigureMenuClick(mx, my, button);
            return true;
        }

        if (waitingForKey) {
            waitingForKey = false;
            keybindTarget = null;
            return true;
        }

        lastClickTime = currentTime;
        menuKeybindWaiting = false;

        if (handleTopBarClick(mx, my, button)) {
            return true;
        }

        if (inRect(mx, my, searchX, searchY, PANEL_WIDTH, HEADER_HEIGHT)) {
            if (button == 1) {
                searchCollapsed = !searchCollapsed;
                if (searchCollapsed) {
                    searchFieldFocused = false;
                }
                saveConfig();
                return true;
            }
            if (button == 0) {
                draggingSearch = true;
                dragOffsetX = mx - searchX;
                dragOffsetY = my - searchY;
                return true;
            }
        }

        if (!searchCollapsed) {
            int rowY = searchY + HEADER_HEIGHT + 2;
            if (inRect(mx, my, searchX + 4, rowY, PANEL_WIDTH - 8, ROW_HEIGHT)) {
                searchFieldFocused = true;
                return true;
            }
            rowY += ROW_HEIGHT + 4;

            for (Module m : getSearchModules()) {
                int next = handleModuleBlockClick(searchX, rowY, m, mx, my, button);
                if (next == CLICK_CONSUMED) {
                    return true;
                }
                rowY = next;
            }
        }

        if (searchFieldFocused && !inRect(mx, my, searchX + 4, searchY + HEADER_HEIGHT + 2, PANEL_WIDTH - 8, ROW_HEIGHT)) {
            searchFieldFocused = false;
        }

        for (Category c : CATS) {
            int[] st = guiManager.getPanelState(c);
            int panelX = st[0];
            int panelY = st[1];
            boolean collapsed = st[2] == 1;
            if (collapsed) continue;

            int moduleY = panelY + HEADER_HEIGHT + 2;
            for (Module module : moduleManager.getByCategory(c)) {
                if (module.isHiddenFromGui()) continue;
                int next = handleModuleBlockClick(panelX, moduleY, module, mx, my, button);
                if (next == CLICK_CONSUMED) return true;
                moduleY = next;
            }

            if (c == Category.QCLIENT
                    && inRect(mx, my, panelX, moduleY, PANEL_WIDTH, NORMAL_ROW_HEIGHT)) {
                menuKeybindWaiting = true;
                return true;
            }
        }

        for (Category c : CATS) {
            int[] st = guiManager.getPanelState(c);
            int x = st[0];
            int y = st[1];
            boolean collapsed = st[2] == 1;

            if (inRect(mx, my, x, y, PANEL_WIDTH, HEADER_HEIGHT)) {
                if (button == 1) {
                    st[2] = collapsed ? 0 : 1;
                    if (st[2] == 1) {
                        for (Module m : moduleManager.getByCategory(c)) expandedModules.remove(m);
                    }
                    saveConfig();
                    return true;
                }
                if (button == 0) {
                    dragging = c;
                    dragOffsetX = mx - x;
                    dragOffsetY = my - y;
                    return true;
                }
                return true;
            }
        }

        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (currentConfigureModule != null) {
            configureScrollOffset -= (int)(verticalAmount * 20);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void drawPillSwitch(DrawContext ctx, int x, int y, int width, int height, float activeT, int alpha) {
        int inactiveBg = 0xFF2A2A2E;
        int bgCol = lerpColor(inactiveBg, accentColor, activeT);

        fillRoundedRect(ctx, x, y, width, height, withAlpha(bgCol, alpha), 3);

        int knobRadius = (height - 4) / 2;
        int startX = x + 2 + knobRadius;
        int endX = x + width - 2 - knobRadius;
        int currentKnobX = Math.round(startX + (endX - startX) * activeT);
        int knobY = y + height / 2;

        fillRoundedRect(ctx, currentKnobX - knobRadius, knobY - knobRadius,
                knobRadius * 2, knobRadius * 2, withAlpha(0xFFFFFFFF, alpha), knobRadius);
    }

    private boolean handleTopBarClick(int mx, int my, int button) {
        int w = client.getWindow().getScaledWidth();
        int h = client.getWindow().getScaledHeight();
        int barY = h - TOP_BTN_HEIGHT - BOTTOM_BAR_PAD;

        int wMacros = getMinecraftTenTextWidth("Macros") + 24;
        int wColor = getMinecraftTenTextWidth("Color") + 24;

        String resetText = resetConfirmPending ? "Confirm?" : "Reset";
        int wReset = getMinecraftTenTextWidth(resetText) + 24;

        int totalW = wMacros + wColor + wReset + TOP_BTN_GAP * 2;
        int startX = (w - totalW) / 2;

        int currentX = startX;

        if (button == 0 && inRect(mx, my, currentX, barY, wMacros, TOP_BTN_HEIGHT)) {
            macroMenuOpen = true;
            resetConfirmPending = false;
            return true;
        }

        currentX += wMacros + TOP_BTN_GAP;

        if (button == 0 && inRect(mx, my, currentX, barY, wColor, TOP_BTN_HEIGHT)) {
            openColorPicker();
            resetConfirmPending = false;
            return true;
        }

        currentX += wColor + TOP_BTN_GAP;

        if (button == 0 && inRect(mx, my, currentX, barY, wReset, TOP_BTN_HEIGHT)) {
            if (!resetConfirmPending) {
                resetConfirmPending = true;
            } else {
                performConfigReset();
                resetConfirmPending = false;
            }
            return true;
        }

        boolean inTopBarZone = inRect(mx, my, startX, barY, totalW, TOP_BTN_HEIGHT);

        if (!inTopBarZone) {
            if (resetConfirmPending) resetConfirmPending = false;
            return false;
        }

        return true;
    }

    private void commitMacroMessageEdit() {
        if (macroMessageEditActive && macroMessageEditTarget != null) {
            macroMessageEditTarget.message = macroEditBuffer.toString();
        }
        macroMessageEditActive = false;
        macroMessageEditTarget = null;
    }

    private void handleMacroMenuClick(int mx, int my, int button) {
        int w = MACRO_MENU_W, h = MACRO_MENU_H;
        int x = (client.getWindow().getScaledWidth() - w) / 2;
        int y = (client.getWindow().getScaledHeight() - h) / 2;

        int contentX = x + MACRO_PAD;
        int contentW = w - MACRO_PAD * 2;

        int btnY = y + h - MACRO_PAD - MACRO_BTN_H;
        int addX = contentX;
        int saveX = contentX + contentW - MACRO_SAVE_BTN_W;
        int cancelX = saveX - MACRO_BTN_GAP - MACRO_CANCEL_BTN_W;

        if (inRect(mx, my, cancelX, btnY, MACRO_CANCEL_BTN_W, MACRO_BTN_H)) {
            commitMacroMessageEdit();
            macroMenuOpen = false;
            macroWaitingForKey = false;
            macroKeybindTarget = null;
            return;
        }

        if (inRect(mx, my, saveX, btnY, MACRO_SAVE_BTN_W, MACRO_BTN_H)) {
            commitMacroMessageEdit();
            guiManager.setMacros(macros);
            saveConfig();
            macroMenuOpen = false;
            macroWaitingForKey = false;
            macroKeybindTarget = null;
            return;
        }

        if (inRect(mx, my, addX, btnY, MACRO_ADD_BTN_W, MACRO_BTN_H)) {
            macros.add(new Macro("", GLFW.GLFW_KEY_UNKNOWN));
            return;
        }

        int sepY = y + MACRO_TITLE_H;
        int headerY = sepY + 8;
        int listTop = headerY + MACRO_COL_HEADER_H;
        int listBottom = y + h - MACRO_PAD - MACRO_BTN_H - 10;

        if (macros.isEmpty()) return;

        int[] cols = macroColumns(contentX, contentW);
        int msgX = cols[0], msgW = cols[1], keyX = cols[2], delX = cols[3];

        int rowY = listTop;
        for (int i = 0; i < macros.size(); i++) {
            if (rowY + MACRO_ROW_H > listBottom) break;
            Macro macro = macros.get(i);

            if (inRect(mx, my, delX, rowY, MACRO_DEL_SIZE, MACRO_ROW_H)) {
                commitMacroMessageEdit();
                macros.remove(i);
                return;
            }

            if (inRect(mx, my, msgX, rowY, msgW, MACRO_ROW_H)) {
                if (macroMessageEditTarget != macro || !macroMessageEditActive) {
                    commitMacroMessageEdit();
                    macroMessageEditTarget = macro;
                    macroEditBuffer = new StringBuilder(macro.message);
                    macroMessageEditActive = true;
                    macroWaitingForKey = false;
                    macroKeybindTarget = null;
                }
                return;
            }

            if (inRect(mx, my, keyX, rowY, MACRO_KEY_W, MACRO_ROW_H)) {
                commitMacroMessageEdit();
                macroKeybindTarget = macro;
                macroWaitingForKey = true;
                return;
            }

            rowY += MACRO_ROW_H + MACRO_ROW_GAP;
        }
    }

    private void handleConfigureMenuClick(int mx, int my, int button) {
        if (currentConfigureModule == null) return;

        int w = CONFIGURE_MENU_W, h = CONFIGURE_MENU_H;
        int x = (client.getWindow().getScaledWidth() - w) / 2;
        int y = (client.getWindow().getScaledHeight() - h) / 2;

        int btnY = y + h - CONFIGURE_PAD - CONFIGURE_BTN_H;
        int closeX = x + w - CONFIGURE_PAD - 80;
        if (inRect(mx, my, closeX, btnY, 80, CONFIGURE_BTN_H)) {
            currentConfigureModule = null;
            configureSearchFocused = false;
            configureSearchQuery = "";
            configureScrollOffset = 0;
            saveConfig();
            return;
        }

        String[] names = getBlockNames(currentConfigureModule);
        boolean[] enabled = getBlockEnabled(currentConfigureModule);
        int[] colors = getBlockColor(currentConfigureModule);

        if (names == null || enabled == null || colors == null) return;

        boolean isStorage = currentConfigureModule instanceof StorageEspModule
                || currentConfigureModule instanceof PearlPredictModule;

        int sepY = y + CONFIGURE_TITLE_H;
        int searchY = sepY + 8;
        int searchW = w - CONFIGURE_PAD * 2;
        if (inRect(mx, my, x + CONFIGURE_PAD, searchY, searchW, 20)) {
            configureSearchFocused = true;
            return;
        } else {
            configureSearchFocused = false;
        }

        List<Integer> filteredIndices = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            if (configureSearchQuery.isEmpty() || names[i].toLowerCase().contains(configureSearchQuery.toLowerCase())) {
                filteredIndices.add(i);
            }
        }

        List<Integer> disabledIndices = new ArrayList<>();
        List<Integer> enabledIndices = new ArrayList<>();
        for (int idx : filteredIndices) {
            if (enabled[idx]) enabledIndices.add(idx);
            else disabledIndices.add(idx);
        }

        int contentY = searchY + 28;
        int listBottom = y + h - CONFIGURE_PAD - CONFIGURE_BTN_H - 10;
        int totalRowH = CONFIGURE_ROW_H + CONFIGURE_ROW_GAP;
        int rows = Math.max(disabledIndices.size(), enabledIndices.size());

        boolean hasBoth = !disabledIndices.isEmpty() && !enabledIndices.isEmpty();
        int colGap = hasBoth ? 12 : 0;
        int colW = hasBoth ? (w - CONFIGURE_PAD * 2 - colGap) / 2 : w - CONFIGURE_PAD * 2;
        int leftX = x + CONFIGURE_PAD;
        int rightX = leftX + colW + colGap;

        if (!isStorage) {
            int globalY = contentY;
            int globalW = w - CONFIGURE_PAD * 2;
            int gBoxSize = 14;
            int gColorX = x + w - CONFIGURE_PAD - gBoxSize - 8;
            int gColorY = globalY + (CONFIGURE_ROW_H - gBoxSize) / 2;
            if (inRect(mx, my, gColorX, gColorY, gBoxSize, gBoxSize)) {
                openBlockColorPicker(0, colors[0]);
                return;
            }
            contentY += CONFIGURE_ROW_H + CONFIGURE_ROW_GAP;
        }

        if (button == 0) {
            for (int i = 0; i < rows; i++) {
                int ry = contentY + (i * totalRowH) - configureScrollOffset;
                if (ry + CONFIGURE_ROW_H < contentY || ry > listBottom) continue;

                if (i < disabledIndices.size()) {
                    int idx = disabledIndices.get(i);
                    if (inRect(mx, my, leftX, ry, colW, CONFIGURE_ROW_H)) {
                        handleConfigureRowClick(leftX, ry, colW, idx, enabled, colors, isStorage);
                        return;
                    }
                }
                if (hasBoth && i < enabledIndices.size()) {
                    int idx = enabledIndices.get(i);
                    if (inRect(mx, my, rightX, ry, colW, CONFIGURE_ROW_H)) {
                        handleConfigureRowClick(rightX, ry, colW, idx, enabled, colors, isStorage);
                        return;
                    }
                }
                if (!hasBoth && i < enabledIndices.size()) {
                    int idx = enabledIndices.get(i);
                    if (inRect(mx, my, leftX, ry, colW, CONFIGURE_ROW_H)) {
                        handleConfigureRowClick(leftX, ry, colW, idx, enabled, colors, isStorage);
                        return;
                    }
                }
            }
        }
    }

    private void handleConfigureRowClick(int x, int y, int w, int index, boolean[] enabled, int[] colors, boolean showColorSwatch) {
        int boxSize = 10;
        int toggleX = x + w - boxSize - 8;
        int toggleY = y + (CONFIGURE_ROW_H - boxSize) / 2;

        if (showColorSwatch) {
            int colorX = toggleX - 12 - 6;
            int colorY = y + (CONFIGURE_ROW_H - 12) / 2;
            if (inRect(mouseX(), mouseY(), colorX, colorY, 12, 12)) {
                openBlockColorPicker(index, colors[index]);
                return;
            }
        }

        if (inRect(mouseX(), mouseY(), x, y, w, CONFIGURE_ROW_H)) {
            enabled[index] = !enabled[index];
            return;
        }
    }

    private void performConfigReset() {
        configManager.resetToDefaults(moduleManager, guiManager);

        guiManager.resetToDefaults();

        accentColor = guiManager.getAccentColor();
        recomputeDerivedPalette();

        int startX = 20;
        int startY = 40;
        for (int i = 0; i < CATS.length; i++) {
            int[] st = guiManager.getPanelState(CATS[i]);
            st[0] = startX + i * (PANEL_WIDTH + 12);
            st[1] = startY;
            st[2] = 0;
        }

        searchX = startX + CATS.length * (PANEL_WIDTH + 12);
        searchY = startY;
        searchCollapsed = false;
        searchQuery = "";
        setSearchState(searchX, searchY, searchCollapsed);

        expandedModules.clear();
        expandAnim.clear();
        toggleAnim.clear();
        hoverStates.clear();

        keybindTarget = null;
        waitingForKey = false;

        resetConfirmPending = false;
    }

    private void handleColorPickerClick(int mx, int my, int button) {
        PickerLayout l = computePickerLayout();

        if (inRect(mx, my, l.cancelX, l.btnY, l.btnW, l.btnH)) {
            editingBlockColor = false;
            blockColorIndex = -1;
            colorSettingTarget = null;
            colorPickerOpen = false;
            return;
        }

        if (colorSettingTarget == null && !editingBlockColor
                && inRect(mx, my, l.rgbX, l.rgbY, l.rgbW, l.rgbH)) {
            pickerRainbow = !pickerRainbow;
            return;
        }

        if (inRect(mx, my, l.okX, l.btnY, l.btnW, l.btnH)) {
            int finalColor = hsvToRgb(pickerHue, pickerSat, pickerVal);

            if (editingBlockColor && blockColorIndex != -1 && currentConfigureModule != null) {
                int[] colors = getBlockColor(currentConfigureModule);
                if (colors != null) {
                    if (currentConfigureModule instanceof StorageEspModule
                            || currentConfigureModule instanceof PearlPredictModule) {
                        colors[blockColorIndex] = finalColor;
                    } else {
                        colors[0] = finalColor;
                        for (int i = 1; i < colors.length; i++) {
                            colors[i] = finalColor;
                        }
                    }
                }
                editingBlockColor = false;
                blockColorIndex = -1;
            } else if (colorSettingTarget != null) {
                if (pickerRainbow) {
                    colorSettingTarget.setRainbow(true);
                } else {
                    colorSettingTarget.setRainbow(false);
                    colorSettingTarget.set(finalColor);
                }
                colorSettingTarget.setPickerOpen(false);
                colorSettingTarget = null;
            } else {
                guiManager.setRainbow(pickerRainbow);
                if (!pickerRainbow) {
                    accentColor = finalColor;
                    guiManager.setAccentColor(accentColor);
                    recomputeDerivedPalette();
                }
            }

            colorPickerOpen = false;
            saveConfig();
            return;
        }

        if (inRect(mx, my, l.svX, l.svY, PICKER_SV_SIZE, PICKER_SV_SIZE)) {
            pickerSat = MathHelper.clamp((mx - l.svX) / (float) PICKER_SV_SIZE, 0f, 1f);
            pickerVal = MathHelper.clamp(1f - (my - l.svY) / (float) PICKER_SV_SIZE, 0f, 1f);
            draggingSv = true;
            return;
        }

        if (inRect(mx, my, l.hueX, l.hueY, l.hueW, l.hueH)) {
            pickerHue = MathHelper.clamp((my - l.hueY) / (float) l.hueH, 0f, 1f) * 360f;
            draggingHue = true;
            return;
        }

        if (!inRect(mx, my, l.px, l.py, PICKER_W, PICKER_H)) {
            editingBlockColor = false;
            blockColorIndex = -1;
            colorSettingTarget = null;
            colorPickerOpen = false;
        }
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            saveConfig();
        }
        if (draggingSearch) {
            draggingSearch = false;
            saveConfig();
        }
        if (draggedSetting != null) {
            draggedSetting = null;
            saveConfig();
        }
        draggingSv = false;
        draggingHue = false;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        double mouseX = click.x();
        double mouseY = click.y();
        int button = click.button();
        int mx = (int) mouseX;
        int my = (int) mouseY;

        if (colorPickerOpen) {
            PickerLayout l = computePickerLayout();
            if (draggingSv) {
                pickerSat = MathHelper.clamp((mx - l.svX) / (float) PICKER_SV_SIZE, 0f, 1f);
                pickerVal = MathHelper.clamp(1f - (my - l.svY) / (float) PICKER_SV_SIZE, 0f, 1f);
            }
            if (draggingHue) {
                pickerHue = MathHelper.clamp((my - l.hueY) / (float) l.hueH, 0f, 1f) * 360f;
            }
            return true;
        }

        if (dragging != null) {
            int[] st = guiManager.getPanelState(dragging);
            st[0] = mx - dragOffsetX;
            st[1] = my - dragOffsetY;
            return true;
        }

        if (draggingSearch) {
            searchX = mx - dragOffsetX;
            searchY = my - dragOffsetY;
            return true;
        }

        if (draggedSetting != null && draggedSetting instanceof NumberSetting) {
            NumberSetting num = (NumberSetting) draggedSetting;
            double progress = MathHelper.clamp((mx - draggedRowX) / (double) draggedRowW, 0d, 1d);
            double val = num.min + progress * (num.max - num.min);
            num.set(val);
            return true;
        }

        return true;
    }

    private int handleModuleBlockClick(int panelX, int moduleY, Module module, int mx, int my, int button) {
        if (inRect(mx, my, panelX, moduleY, PANEL_WIDTH, ROW_HEIGHT)) {
            if (button == 0) {
                module.toggle();
                saveConfig();
            } else if (button == 1) {
                if (expandedModules.contains(module)) {
                    expandedModules.remove(module);
                } else {
                    expandedModules.add(module);
                }
                saveConfig();
            }
            return CLICK_CONSUMED;
        }

        int rowBottom = moduleY + ROW_HEIGHT;
        float anim = expandAnim.getOrDefault(module, expandedModules.contains(module) ? 1f : 0f);

        if (anim < 0.5f) return rowBottom;

        int blockX = panelX + SETTINGS_INDENT;
        int blockW = PANEL_WIDTH - SETTINGS_INDENT * 2;
        int fullH = computeInlineSettingsHeight(module);

        if (inRect(mx, my, blockX, rowBottom, blockW, fullH)) {
            int rowY = rowBottom + SETTINGS_ROW_PAD_TOP;

            for (Setting<?> s : module.getSettings()) {
                int rh = settingsRowHeight(s);
                if (inRect(mx, my, blockX, rowY, blockW, rh)) {
                    handleSettingClick(module, s, blockX, rowY, rh, blockW, mx, my, button);
                    return CLICK_CONSUMED;
                }
                rowY += rh;
            }

            if (inRect(mx, my, blockX, rowY, blockW, NORMAL_ROW_HEIGHT)) {
                keybindTarget = module;
                waitingForKey = true;
                return CLICK_CONSUMED;
            }
        }

        return rowBottom + Math.round(fullH * anim);
    }

    private void handleSettingClick(Module module, Setting<?> setting, int x, int y, int rowH, int width, int mx, int my, int button) {
        if (setting instanceof NumberSetting) {
            if (button == 0) {
                draggedSetting = setting;
                draggedRowX = x + 8;
                draggedRowW = width - 26;
                NumberSetting num = (NumberSetting) setting;
                double progress = MathHelper.clamp((mx - draggedRowX) / (double) draggedRowW, 0d, 1d);
                double val = num.min + progress * (num.max - num.min);
                num.set(val);
                saveConfig();
            }
        } else if (setting instanceof BooleanSetting) {
            BooleanSetting bool = (BooleanSetting) setting;
            if (bool.name.equals("Configure") && getBlockNames(module) != null) {
                currentConfigureModule = module;
                configureScrollOffset = 0;
                return;
            } else if (bool.name.equals("Color") && getBlockColor(module) != null) {
                openBlockColorPicker(0, getBlockColor(module)[0]);
                return;
            }
            bool.set(!bool.get());
            saveConfig();
        } else if (setting instanceof ColorSetting) {
            openColorPicker((ColorSetting) setting);
        } else if (setting instanceof StringSetting) {
            if (button == 0) {
                if (stringSettingEditActive && stringSettingEditTarget == setting) {
                    commitStringSettingEdit();
                } else {
                    commitStringSettingEdit();
                    stringSettingEditTarget = setting;
                    stringSettingEditBuffer = new StringBuilder(setting.get().toString());
                    stringSettingEditActive = true;
                }
            }
        }
    }

    private void commitStringSettingEdit() {
        if (stringSettingEditActive && stringSettingEditTarget instanceof StringSetting) {
            ((StringSetting) stringSettingEditTarget).set(stringSettingEditBuffer.toString());
            saveConfig();
        }
        stringSettingEditActive = false;
        stringSettingEditTarget = null;
        stringSettingEditBuffer = new StringBuilder();
    }

    private void cancelStringSettingEdit() {
        stringSettingEditActive = false;
        stringSettingEditTarget = null;
        stringSettingEditBuffer = new StringBuilder();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.getKeycode();
        int scanCode = input.scancode();
        int modifiers = input.modifiers();
        if (menuKeybindWaiting) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                menuKeybindWaiting = false;
                return true;
            }
            guiManager.setMenuKey(keyCode);
            menuKeybindWaiting = false;
            saveConfig();
            return true;
        }
        if (macroWaitingForKey && macroKeybindTarget != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                macroKeybindTarget.keybind = GLFW.GLFW_KEY_UNKNOWN;
            } else {
                macroKeybindTarget.keybind = keyCode;
            }
            macroWaitingForKey = false;
            macroKeybindTarget = null;
            return true;
        }

        if (macroMessageEditActive && macroMessageEditTarget != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                macroMessageEditActive = false;
                macroMessageEditTarget = null;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                macroMessageEditTarget.message = macroEditBuffer.toString();
                macroMessageEditActive = false;
                macroMessageEditTarget = null;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (macroEditBuffer.length() > 0) {
                    macroEditBuffer.deleteCharAt(macroEditBuffer.length() - 1);
                }
                return true;
            }
            return true;
        }

        if (stringSettingEditActive && stringSettingEditTarget != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                cancelStringSettingEdit();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitStringSettingEdit();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (stringSettingEditBuffer.length() > 0) {
                    stringSettingEditBuffer.deleteCharAt(stringSettingEditBuffer.length() - 1);
                }
                return true;
            }
            return true;
        }

        if (configureSearchFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                configureSearchFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!configureSearchQuery.isEmpty()) {
                    configureSearchQuery = configureSearchQuery.substring(0, configureSearchQuery.length() - 1);
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                    || keyCode == GLFW.GLFW_KEY_LEFT_CONTROL || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
                    || keyCode == GLFW.GLFW_KEY_LEFT_ALT || keyCode == GLFW.GLFW_KEY_RIGHT_ALT) {
                return true;
            }
            return true;
        }

        if (waitingForKey && keybindTarget != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                keybindTarget.setKeybind(GLFW.GLFW_KEY_UNKNOWN);
            } else {
                keybindTarget.setKeybind(keyCode);
            }
            waitingForKey = false;
            keybindTarget = null;
            saveConfig();
            return true;
        }

        if (searchFieldFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                searchFieldFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!searchQuery.isEmpty()) {
                    searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_LEFT_SHIFT || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT
                    || keyCode == GLFW.GLFW_KEY_LEFT_CONTROL || keyCode == GLFW.GLFW_KEY_RIGHT_CONTROL
                    || keyCode == GLFW.GLFW_KEY_LEFT_ALT || keyCode == GLFW.GLFW_KEY_RIGHT_ALT) {
                return true;
            }
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (macroMenuOpen) {
                macroMenuOpen = false;
                macroMessageEditTarget = null;
                macroMessageEditActive = false;
                macroWaitingForKey = false;
                macroKeybindTarget = null;
                return true;
            }
            if (currentConfigureModule != null) {
                currentConfigureModule = null;
                configureSearchFocused = false;
                configureSearchQuery = "";
                configureScrollOffset = 0;
                saveConfig();
                return true;
            }
            if (colorPickerOpen) {
                editingBlockColor = false;
                blockColorIndex = -1;
                colorSettingTarget = null;
                colorPickerOpen = false;
                return true;
            }

            waitingForKey = false;
            keybindTarget = null;
            searchFieldFocused = false;
            resetConfirmPending = false;
            commitStringSettingEdit();
            menuKeybindWaiting = false;

            expandedModules.clear();
            expandAnim.clear();

            colorPickerAnim = 0f;
            macroMenuAnim = 0f;
            configureAnim = 0f;

            dragging = null;
            draggingSearch = false;
            draggedSetting = null;

            guiManager.close();
            return true;
        }

        return false;
    }

    @Override
    public boolean charTyped(CharInput input) {
        char chr = (char) input.codepoint();
        int modifiers = input.modifiers();
        if (stringSettingEditActive && stringSettingEditTarget != null) {
            if (chr >= ' ' && chr < 0x7F) {
                stringSettingEditBuffer.append(chr);
                return true;
            }
            return false;
        }

        if (macroMessageEditActive && macroMessageEditTarget != null) {
            if (chr >= ' ' && chr < 0x7F) {
                macroEditBuffer.append(chr);
                return true;
            }
            return false;
        }

        if (configureSearchFocused) {
            if (chr >= ' ') {
                configureSearchQuery += chr;
            }
            return true;
        }

        if (searchFieldFocused) {
            if (chr >= ' ') {
                searchQuery += chr;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        commitStringSettingEdit();
        saveConfig();
        menuKeybindWaiting = false;
        guiManager.close();
    }
}