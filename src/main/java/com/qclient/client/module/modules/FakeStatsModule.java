package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.StringSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.scoreboard.*;
import net.minecraft.scoreboard.number.BlankNumberFormat;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

public final class FakeStatsModule extends Module {
    private static final String OBJECTIVE_NAME = "qclient_fake_stats";
    private final MinecraftClient mc = MinecraftClient.getInstance();

    // Settings using your codebase's design style
    private final StringSetting money = new StringSetting("Money", "Displayed money", "300M");
    private final StringSetting shards = new StringSetting("Shards", "Displayed shards", "60");
    private final StringSetting kills = new StringSetting("Kills", "Displayed kills", "0");
    private final StringSetting deaths = new StringSetting("Deaths", "Displayed deaths", "100");
    private final StringSetting playtime = new StringSetting("Playtime", "Displayed playtime", "67d 7h");

    private ScoreboardObjective originalObjective;
    private String originalObjectiveName;
    private ScoreboardObjective customObjective;
    private AppliedStats appliedStats;
    private Object lastWorld;
    private boolean needsRefresh;

    public FakeStatsModule() {
        super("Fake Stats", "Spoofs your scoreboard stats", Category.DONUT);
        this.addSetting(this.money);
        this.addSetting(this.shards);
        this.addSetting(this.kills);
        this.addSetting(this.deaths);
        this.addSetting(this.playtime);
        this.applyCurrentValues();
    }

    @Override
    public void onEnable() {
        this.lastWorld = this.mc.world;
        this.originalObjective = null;
        this.originalObjectiveName = null;
        this.customObjective = null;
        this.applyCurrentValues();
        this.needsRefresh = true;
    }

    @Override
    public void onDisable() {
        this.restoreOriginalScoreboard();
        this.lastWorld = null;
        this.originalObjective = null;
        this.originalObjectiveName = null;
        this.customObjective = null;
        this.needsRefresh = false;
    }

    @Override
    public void onTick() {
        if (this.mc.world == null || this.mc.player == null) {
            this.originalObjective = null;
            this.originalObjectiveName = null;
            this.customObjective = null;
            this.lastWorld = null;
            return;
        }

        if (this.mc.world != this.lastWorld) {
            this.originalObjective = null;
            this.originalObjectiveName = null;
            this.customObjective = null;
            this.lastWorld = this.mc.world;
            this.needsRefresh = true;
        }

        this.captureOriginalObjective();
        Scoreboard scoreboard = this.mc.world.getScoreboard();

        if (this.originalObjective != null && !scoreboard.getObjectives().contains(this.originalObjective)) {
            this.originalObjective = null;
            this.captureOriginalObjective();
        }

        this.syncAppliedStatsWithSettings();
        this.rebuildIfPossible(scoreboard);

        if (this.customObjective != null && scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR) != this.customObjective) {
            scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, this.customObjective);
        }
    }

    private void applyCurrentValues() {
        this.appliedStats = new AppliedStats(
                this.sanitize(this.money.get(), "0"),
                this.sanitize(this.shards.get(), "0"),
                this.sanitize(this.kills.get(), "0"),
                this.sanitize(this.deaths.get(), "100"),
                this.sanitize(this.playtime.get(), "0m")
        );
        this.needsRefresh = true;
    }

    private void syncAppliedStatsWithSettings() {
        AppliedStats current = new AppliedStats(
                this.sanitize(this.money.get(), "0"),
                this.sanitize(this.shards.get(), "0"),
                this.sanitize(this.kills.get(), "0"),
                this.sanitize(this.deaths.get(), "100"),
                this.sanitize(this.playtime.get(), "0m")
        );
        if (this.appliedStats == null || !this.appliedStats.signature().equals(current.signature())) {
            this.appliedStats = current;
            this.needsRefresh = true;
        }
    }

    private void captureOriginalObjective() {
        if (this.mc.world != null) {
            Scoreboard scoreboard = this.mc.world.getScoreboard();
            ScoreboardObjective current = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
            if (current != null && !OBJECTIVE_NAME.equals(current.getName())) {
                this.originalObjective = current;
                this.originalObjectiveName = current.getName();
            } else if (this.originalObjective == null || !scoreboard.getObjectives().contains(this.originalObjective)) {
                if (this.originalObjectiveName != null) {
                    ScoreboardObjective namedObjective = scoreboard.getNullableObjective(this.originalObjectiveName);
                    if (namedObjective != null && !OBJECTIVE_NAME.equals(namedObjective.getName())) {
                        this.originalObjective = namedObjective;
                        return;
                    }
                }

                for (ScoreboardObjective objective : scoreboard.getObjectives()) {
                    if (!OBJECTIVE_NAME.equals(objective.getName())) {
                        this.originalObjective = objective;
                        this.originalObjectiveName = objective.getName();
                        return;
                    }
                }
            }
        }
    }

    private void rebuildIfPossible(Scoreboard scoreboard) {
        if (this.needsRefresh && this.appliedStats != null) {
            ScoreboardObjective existing = scoreboard.getNullableObjective(OBJECTIVE_NAME);
            if (existing != null) {
                scoreboard.removeObjective(existing);
            }

            // Generate title display (uses player name in white format: &f%player%)
            String playerName = this.mc.player != null ? this.mc.player.getName().getString() : "Player";
            Text title = this.parseText("&f" + playerName);

            this.customObjective = scoreboard.addObjective(
                    OBJECTIVE_NAME,
                    ScoreboardCriterion.DUMMY,
                    title,
                    ScoreboardCriterion.RenderType.INTEGER,
                    true,
                    BlankNumberFormat.INSTANCE
            );

            scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, this.customObjective);

            // Generate parsed visual lines using hex formatting support
            List<Text> lines = new ArrayList<>();
            lines.add(this.parseText("&a&l$ &f" + this.appliedStats.money()));
            lines.add(this.parseText("&#a503fc★ &f" + this.appliedStats.shards()));
            lines.add(this.parseText("&#FF0000🗡 &f" + this.appliedStats.kills()));
            lines.add(this.parseText("&#fc7703☠ &f" + this.appliedStats.deaths()));
            lines.add(this.parseText("&e⌚ &f" + this.appliedStats.playtime()));

            for (int i = 0; i < lines.size(); ++i) {
                Text lineText = lines.get(i);
                final int index = i;

                // Uses standard ScoreHolder functional lambda to prevent version-specific API issues
                ScoreHolder holder = () -> "fake_stats_line_" + index;
                ScoreAccess score = scoreboard.getOrCreateScore(holder, this.customObjective);
                score.setScore(lines.size() - i);
                score.setDisplayText(lineText);
                score.setNumberFormat(BlankNumberFormat.INSTANCE);
            }

            this.needsRefresh = false;
        }
    }

    // Robust parsing engine for style formatting (& and &#RRGGBB)
    private Text parseText(String input) {
        MutableText result = Text.empty();
        Style style = Style.EMPTY;

        int i = 0;
        StringBuilder currentSegment = new StringBuilder();

        while (i < input.length()) {
            if (input.charAt(i) == '&' && i + 1 < input.length()) {
                char next = input.charAt(i + 1);
                if (next == '#' && i + 7 < input.length()) {
                    String hex = input.substring(i + 2, i + 8);
                    try {
                        int rgb = Integer.parseInt(hex, 16);
                        if (currentSegment.length() > 0) {
                            result.append(Text.literal(currentSegment.toString()).setStyle(style));
                            currentSegment.setLength(0);
                        }
                        style = style.withColor(TextColor.fromRgb(rgb));
                        i += 8;
                        continue;
                    } catch (NumberFormatException ignored) {}
                } else {
                    Formatting formatting = this.getFormatting(next);
                    if (formatting != null) {
                        if (currentSegment.length() > 0) {
                            result.append(Text.literal(currentSegment.toString()).setStyle(style));
                            currentSegment.setLength(0);
                        }
                        if (formatting.isModifier()) {
                            style = style.withFormatting(formatting);
                        } else {
                            style = Style.EMPTY.withFormatting(formatting);
                        }
                        i += 2;
                        continue;
                    }
                }
            }
            currentSegment.append(input.charAt(i));
            i++;
        }

        if (currentSegment.length() > 0) {
            result.append(Text.literal(currentSegment.toString()).setStyle(style));
        }

        return result;
    }

    private Formatting getFormatting(char c) {
        for (Formatting f : Formatting.values()) {
            if (f.getCode() == c) {
                return f;
            }
        }
        return null;
    }

    private void restoreOriginalScoreboard() {
        if (this.mc.world != null) {
            Scoreboard scoreboard = this.mc.world.getScoreboard();
            ScoreboardObjective existing = scoreboard.getNullableObjective(OBJECTIVE_NAME);
            if (existing != null) {
                scoreboard.removeObjective(existing);
            }

            if (this.originalObjective != null && scoreboard.getObjectives().contains(this.originalObjective)) {
                scoreboard.setObjectiveSlot(ScoreboardDisplaySlot.SIDEBAR, this.originalObjective);
            }
        }
    }

    private String sanitize(String value, String fallback) {
        if (value == null) {
            return fallback;
        } else {
            String trimmed = value.trim();
            return trimmed.isEmpty() ? fallback : trimmed;
        }
    }

    private static record AppliedStats(String money, String shards, String kills, String deaths, String playtime) {
        private String signature() {
            return this.money + "|" + this.shards + "|" + this.kills + "|" + this.deaths + "|" + this.playtime;
        }
    }
}