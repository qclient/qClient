package com.qclient.client.module.modules;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.qclient.client.QClient;
import com.qclient.client.gui.GuiManager;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OldRtpModule extends Module {

    private static final Logger LOGGER = LoggerFactory.getLogger("qclient-old-rtp");

    private final MinecraftClient mc = MinecraftClient.getInstance();

    // Set by the command callback, consumed on the next client tick.
    // We do NOT open the screen directly from the command callback because
    // ChatScreen closes itself (calling client.setScreen(...)) immediately
    // after dispatching the typed command, which would stomp our screen
    // the instant it opened.
    private volatile boolean pendingOpen = false;

    public OldRtpModule() {
        super("Old RTP", "Restores the old RTP menu", Category.DONUT);
        registerCommand();
        registerTickListener();
    }

    private void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // Register ONLY the lowercase base command.
            // This prevents the tab-menu from showing 8 different versions.
            dispatcher.register(
                    ClientCommandManager.literal("rtp")
                            .executes(context -> handleBareCommand("rtp"))
                            .then(ClientCommandManager.argument("args", StringArgumentType.greedyString())
                                    .executes(context -> {
                                        String args = StringArgumentType.getString(context, "args");
                                        sendServerCommand("rtp " + args);
                                        return 1;
                                    })
                            )
            );
        });
    }

    private int handleBareCommand(String literal) {
        if (!this.isEnabled()) {
            sendServerCommand(literal);
            return 1;
        }

        pendingOpen = true;
        return 1;
    }

    private void sendServerCommand(String command) {
        if (mc.getNetworkHandler() != null) {
            mc.getNetworkHandler().sendPacket(new CommandExecutionC2SPacket(command));
        }
    }

    /**
     * Generates every case permutation of the given string
     * (e.g. "rtp" -> ["rtp", "Rtp", "rTp", "rtP", "RTp", "RtP", "rTP", "RTP"]).
     */
    private static List<String> caseVariants(String s) {
        List<String> result = new ArrayList<>();
        int n = s.length();
        int total = 1 << n;
        for (int mask = 0; mask < total; mask++) {
            StringBuilder sb = new StringBuilder(n);
            for (int i = 0; i < n; i++) {
                char c = s.charAt(i);
                boolean upper = (mask & (1 << i)) != 0;
                sb.append(upper ? Character.toUpperCase(c) : Character.toLowerCase(c));
            }
            result.add(sb.toString());
        }
        return result;
    }

    private void registerTickListener() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!pendingOpen) return;
            pendingOpen = false;

            if (client.player == null) return;

            try {
                client.setScreen(new OldRtpScreen(client.player.getInventory()));
            } catch (Throwable t) {
                LOGGER.error("[OldRtpModule] Exception while opening screen", t);
            }
        });
    }

    // ============================================================
    // CUSTOM GUI SCREEN CLASS
    // Uses a REAL vanilla 3-row chest (GenericContainerScreenHandler +
    // GenericContainerScreen) so it renders with the authentic chest
    // texture/layout, instead of a hand-drawn background.
    //
    // This is entirely client-side: the backing inventory is a fresh
    // SimpleInventory that only exists locally, and every slot click is
    // intercepted so nothing ever actually moves an item (which would
    // desync the client's inventory from the server, since there's no
    // real server-side container open for this screen).
    // ============================================================
    public static class OldRtpScreen extends GenericContainerScreen {

        private static final int ROWS = 3;
        private static final int SLOT_COUNT = ROWS * 9; // 27

        // Backing inventory for the fake chest's top half.
        private final SimpleInventory rtpInventory;

        // Maps a slot index (0-26, position within rtpInventory) to the
        // command that should run when that slot is clicked.
        private final Map<Integer, String> slotCommands = new HashMap<>();

        public OldRtpScreen(PlayerInventory playerInventory) {
            this(playerInventory, buildInventory());
        }

        private OldRtpScreen(PlayerInventory playerInventory, SimpleInventory inventory) {
            super(
                    new GenericContainerScreenHandler(
                            ScreenHandlerType.GENERIC_9X3,
                            0,
                            playerInventory,
                            inventory,
                            ROWS
                    ),
                    playerInventory,
                    Text.literal("Random Teleport")
            );
            this.rtpInventory = inventory;

            // Overworld regions on the left, centered in the middle row (row 2 = indices 9-17)
            addOption(9, Items.GRASS_BLOCK, "East", "rtp east");
            addOption(10, Items.GRASS_BLOCK, "West", "rtp west");
            addOption(11, Items.GRASS_BLOCK, "EU West", "rtp eu west");
            addOption(12, Items.GRASS_BLOCK, "EU Central", "rtp eu central");
            addOption(13, Items.GRASS_BLOCK, "Oceania", "rtp oceania");
            addOption(14, Items.GRASS_BLOCK, "Asia", "rtp asia");

            // Slot 8 of the row (index 16) = Nether, slot 9 of the row (index 17) = End
            addOption(16, Items.NETHERRACK, "Nether", "rtp nether");
            addOption(17, Items.END_STONE, "End", "rtp end");
        }

        private static SimpleInventory buildInventory() {
            return new SimpleInventory(SLOT_COUNT);
        }

        private void addOption(int slot, Item item, String name, String command) {
            ItemStack stack = new ItemStack(item);

            int accentColor = QClient.getInstance().getGuiManager().getAccentColor() & 0xFFFFFF;

            Style nameStyle = Style.EMPTY
                    .withColor(TextColor.fromRgb(accentColor))
                    .withItalic(false);
            Style clickLoreStyle = Style.EMPTY
                    .withColor(TextColor.fromRgb(0xFFFFFF))
                    .withItalic(false);

            stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name).setStyle(nameStyle));
            stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(
                    Text.literal("Click to rtp").setStyle(clickLoreStyle)
            )));

            rtpInventory.setStack(slot, stack);
            slotCommands.put(slot, command);
        }

        /**
         * Finds the slot under the given screen coordinates.
         * HandledScreen's own getSlotAt(double, double) is private, so we
         * replicate its hit-test here: each slot occupies a 16x16 box at
         * (this.x + slot.x, this.y + slot.y), matching vanilla's layout.
         */
        private Slot findSlotAt(double mouseX, double mouseY) {
            for (Slot slot : this.handler.slots) {
                int slotX = this.x + slot.x;
                int slotY = this.y + slot.y;
                if (mouseX >= slotX && mouseX < slotX + 16 && mouseY >= slotY && mouseY < slotY + 16) {
                    return slot;
                }
            }
            return null;
        }

        @Override
        public boolean mouseClicked(Click click, boolean doubleClick) {
            double mouseX = click.x();
            double mouseY = click.y();
            int button = click.button();
            Slot slot = findSlotAt(mouseX, mouseY);

            if (slot != null) {
                // Any click on a slot belonging to our fake inventory is
                // intercepted: run the mapped command (if any) and always
                // swallow the click so nothing gets picked up/moved. This
                // also blocks interaction with the player's own inventory
                // slots shown below the chest, avoiding client/server
                // inventory desync since this container isn't real.
                if (slot.inventory == this.rtpInventory) {
                    String command = slotCommands.get(slot.getIndex());
                    if (command != null) {
                        MinecraftClient client = MinecraftClient.getInstance();
                        if (client.getNetworkHandler() != null) {
                            client.getNetworkHandler().sendPacket(new CommandExecutionC2SPacket(command));
                        }
                        this.close();
                    }
                }
                return true;
            }

            return super.mouseClicked(click, doubleClick);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}