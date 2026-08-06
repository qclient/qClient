package com.qclient.client.module.modules;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class FakePayModule extends Module {

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public FakePayModule() {
        super("Fake Pay", "Simulates player transaction commands locally with visual/audio effects.", Category.DONUT);
        registerCommand();
    }

    private void registerCommand() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // Registering the command simply as "pay"
            dispatcher.register(ClientCommandManager.literal("pay")
                    .then(ClientCommandManager.argument("player", StringArgumentType.word())
                            .suggests((context, builder) -> {
                                if (mc.getNetworkHandler() != null) {
                                    for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
                                        builder.suggest(entry.getProfile().name());
                                    }
                                }
                                return builder.buildFuture();
                            })
                            .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                    .suggests((context, builder) -> {
                                        builder.suggest("100");
                                        builder.suggest("1000");
                                        builder.suggest("100k");
                                        builder.suggest("1M");
                                        builder.suggest("10B");
                                        builder.suggest("1T");
                                        return builder.buildFuture();
                                    })
                                    .executes(context -> {
                                        String player = StringArgumentType.getString(context, "player");
                                        String amountInput = StringArgumentType.getString(context, "amount");

                                        // The logic here is already robust.
                                        // By using .toLowerCase() in parseAmount(),
                                        // it handles "100k", "100K", "100k" etc.

                                        if (!this.isEnabled()) {
                                            // Sending as lowercase ensures the server receives the command
                                            // in the format it expects.
                                            sendDirectServerCommand("pay " + player + " " + amountInput);
                                            return 1;
                                        }

                                        try {
                                            double numericAmount = parseAmount(amountInput);
                                            String formattedAmount = formatAmount(numericAmount);
                                            executeFakePay(player, formattedAmount);
                                        } catch (NumberFormatException e) {
                                            executeErrorFeedback();
                                        }
                                        return 1;
                                    })
                            )
                    )
            );
        });
    }
    /**
     * Constructs and sends the execution packet directly to bypassing client-side command hooks.
     */
    private void sendDirectServerCommand(String command) {
        if (mc.getNetworkHandler() != null) {
            // Sends direct C2S packet
            mc.getNetworkHandler().sendPacket(new CommandExecutionC2SPacket(command));
        }
    }

    private void executeFakePay(String player, String formattedAmount) {
        if (mc.player == null) return;

        Text message = Text.literal("You paid ")
                .formatted(Formatting.WHITE)
                .append(Text.literal(player).formatted(Formatting.WHITE))
                .append(Text.literal(" ").formatted(Formatting.WHITE))
                .append(Text.literal("$ ").formatted(Formatting.GREEN))
                .append(Text.literal(formattedAmount).formatted(Formatting.WHITE));

        mc.player.sendMessage(message, false);
        mc.player.sendMessage(message, true);

        mc.getSoundManager().play(PositionedSoundInstance.ui(
                SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
                0.6f
        ));
    }

    private void executeErrorFeedback() {
        if (mc.player == null) return;

        Text errorMessage = Text.literal("This number is invalid")
                .formatted(Formatting.RED);

        mc.player.sendMessage(errorMessage, false);
        mc.player.sendMessage(errorMessage, true);

        mc.getSoundManager().play(PositionedSoundInstance.ui(
                SoundEvents.ENTITY_VILLAGER_NO,
                0.6f
        ));
    }

    private double parseAmount(String input) throws NumberFormatException {
        input = input.trim().toLowerCase();
        double multiplier = 1.0;

        if (input.endsWith("k")) {
            multiplier = 1_000.0;
            input = input.substring(0, input.length() - 1);
        } else if (input.endsWith("m")) {
            multiplier = 1_000_000.0;
            input = input.substring(0, input.length() - 1);
        } else if (input.endsWith("b")) {
            multiplier = 1_000_000_000.0;
            input = input.substring(0, input.length() - 1);
        } else if (input.endsWith("t")) {
            multiplier = 1_000_000_000_000.0;
            input = input.substring(0, input.length() - 1);
        }

        return Double.parseDouble(input) * multiplier;
    }

    private String formatAmount(double value) {
        if (value >= 1_000_000_000_000.0) {
            return formatValue(value / 1_000_000_000_000.0) + "T";
        }
        if (value >= 1_000_000_000.0) {
            return formatValue(value / 1_000_000_000.0) + "B";
        }
        if (value >= 1_000_000.0) {
            return formatValue(value / 1_000_000.0) + "M";
        }
        if (value >= 1_000.0) {
            return formatValue(value / 1_000.0) + "K";
        }
        return formatValue(value);
    }

    private String formatValue(double val) {
        double rounded = Math.round(val * 10.0) / 10.0;
        if (rounded == (long) rounded) {
            return String.format("%d", (long) rounded);
        } else {
            return String.format("%.1f", rounded).replace(',', '.');
        }
    }
}