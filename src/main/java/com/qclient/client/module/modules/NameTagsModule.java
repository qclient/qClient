package com.qclient.client.module.modules;

import com.qclient.client.module.Category;
import com.qclient.client.module.Module;
import com.qclient.client.module.settings.BooleanSetting;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class NameTagsModule extends Module {

    public static NameTagsModule INSTANCE;

    private final MinecraftClient mc = MinecraftClient.getInstance();

    public final BooleanSetting showIcons = new BooleanSetting(
            "Show Icons",
            "Render item icons above the nametag.",
            true
    );

    public final BooleanSetting showMobs = new BooleanSetting(
            "Show Mobs",
            "Render nametags above passive/hostile mobs.",
            false
    );

    public final BooleanSetting showItemEntities = new BooleanSetting(
            "Show Drops",
            "Render a name label above dropped item entities on the ground.",
            true
    );

    public final BooleanSetting showSpawners = new BooleanSetting(
            "Show Spawners",
            "Render a label above mob spawners showing which mob they spawn.",
            true
    );

    private final List<EntityLabel> entityLabels = new ArrayList<>();
    private final List<SpawnerLabel> spawnerLabels = new ArrayList<>();

    private final Set<BlockPos> spawnerPositions = new HashSet<>();
    private static final int SPAWNER_SCAN_INTERVAL = 20;
    private int spawnerScanCooldown = 0;
    private boolean registered = false;

    public NameTagsModule() {
        super("Name Tags", "Renders highly descriptive and stylized nametags above entities.", Category.RENDER);
        addSetting(showIcons);
        addSetting(showMobs);
        addSetting(showItemEntities);
        addSetting(showSpawners);
        INSTANCE = this;
    }

    @Override
    public void onEnable() {
        if (!registered) {
            WorldRenderEvents.AFTER_ENTITIES.register(this::onWorldRender);
            HudRenderCallback.EVENT.register(this::onHudRender);
            registered = true;
        }
    }

    @Override
    public void onDisable() {}

    private void onWorldRender(WorldRenderContext context) {
        if (!isEnabled()) return;
        if (mc.world == null || mc.player == null) return;

        float tickDelta = mc.getRenderTickCounter().getTickProgress(true);
        Camera camera = context.gameRenderer().getCamera();
        Vec3d cameraPos = camera.getCameraPos();

        Matrix4f projMatrix = context.gameRenderer().getBasicProjectionMatrix(
                (float) mc.options.getFov().getValue());
        Quaternionf camRot = camera.getRotation();
        Quaternionf camRotConjugate = new Quaternionf(camRot).conjugate();
        Matrix4f viewMatrix = new Matrix4f().rotation(camRotConjugate);
        Matrix4f viewProj = new Matrix4f(projMatrix).mul(viewMatrix);

        int scaledWidth = mc.getWindow().getScaledWidth();
        int scaledHeight = mc.getWindow().getScaledHeight();

        entityLabels.clear();
        spawnerLabels.clear();

        for (Entity entity : mc.world.getEntities()) {
            if (!shouldRender(entity, cameraPos)) continue;

            double x = MathHelper.lerp(tickDelta, entity.lastRenderX, entity.getX());
            double y = MathHelper.lerp(tickDelta, entity.lastRenderY, entity.getY());
            double z = MathHelper.lerp(tickDelta, entity.lastRenderZ, entity.getZ());

            double entityHeight = entity.getBoundingBox().getLengthY();
            double heightOffset = entityHeight + 0.5;
            if (entity instanceof LivingEntity living && living.isSneaking()) heightOffset -= 0.15;

            Vec3d worldPos = new Vec3d(x - cameraPos.x, y + heightOffset - cameraPos.y, z - cameraPos.z);
            double[] screen = worldToScreen(worldPos, viewProj, scaledWidth, scaledHeight);
            if (screen == null) continue;

            double distance = cameraPos.distanceTo(entity.getEntityPos());
            entityLabels.add(new EntityLabel(entity, screen[0], screen[1], distance));
        }

        if (showSpawners.isEnabled()) {
            if (spawnerScanCooldown <= 0) {
                scanForSpawners();
                spawnerScanCooldown = SPAWNER_SCAN_INTERVAL;
            } else {
                spawnerScanCooldown--;
            }

            for (BlockPos pos : spawnerPositions) {
                double dx = pos.getX() + 0.5 - cameraPos.x;
                double dy = pos.getY() + 0.5 - cameraPos.y;
                double dz = pos.getZ() + 0.5 - cameraPos.z;
                if (dx * dx + dy * dy + dz * dz > 64.0 * 64.0) continue;

                if (!(mc.world.getBlockEntity(pos) instanceof MobSpawnerBlockEntity spawnerBlockEntity)) continue;

                Vec3d worldPos = new Vec3d(pos.getX() + 0.5 - cameraPos.x, pos.getY() + 1.3 - cameraPos.y, pos.getZ() + 0.5 - cameraPos.z);
                double[] screen = worldToScreen(worldPos, viewProj, scaledWidth, scaledHeight);
                if (screen == null) continue;

                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                Entity rendered = spawnerBlockEntity.getLogic().getRenderedEntity(mc.world, pos);
                String mobName = rendered != null ? rendered.getType().getName().getString() : "Empty";

                spawnerLabels.add(new SpawnerLabel(mobName, screen[0], screen[1], distance));
            }
        }
    }

    private void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        if (!isEnabled()) return;

        for (EntityLabel label : entityLabels) {
            drawLabel(context, label);
        }
        for (SpawnerLabel label : spawnerLabels) {
            drawSpawnerLabel(context, label);
        }
    }

    private double[] worldToScreen(Vec3d cameraRelativePos, Matrix4f viewProj, int scaledWidth, int scaledHeight) {
        Vector4f clip = new Vector4f(
                (float) cameraRelativePos.x,
                (float) cameraRelativePos.y,
                (float) cameraRelativePos.z,
                1.0f
        );

        viewProj.transform(clip);

        if (clip.w <= 0.001f) return null;

        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;

        double screenX = (ndcX * 0.5 + 0.5) * scaledWidth;
        double screenY = (1.0 - (ndcY * 0.5 + 0.5)) * scaledHeight;

        return new double[]{screenX, screenY};
    }

    private boolean shouldRender(Entity entity, Vec3d cameraPos) {
        if (entity == null || !entity.isAlive()) return false;
        if (cameraPos.distanceTo(entity.getEntityPos()) > 64.0) return false;

        if (entity == mc.player) {
            return !mc.options.getPerspective().isFirstPerson();
        }
        if (entity instanceof PlayerEntity) return true;
        if (entity instanceof ItemEntity) return showItemEntities.isEnabled();

        return showMobs.isEnabled() && entity instanceof MobEntity;
    }

    private void drawLabel(DrawContext context, EntityLabel label) {
        Entity entity = label.entity;
        TextRenderer tr = mc.textRenderer;

        if (entity instanceof ItemEntity itemEntity) {
            drawItemLabel(context, itemEntity, label);
            return;
        }

        Text displayName = entity.getDisplayName();
        if (displayName == null) return;

        String name = displayName.getString();
        String healthText = "";
        int healthColor = 0xFFFFFFFF;

        if (entity instanceof LivingEntity living) {
            float health = living.getHealth();
            float maxHealth = living.getMaxHealth();
            int percent = maxHealth > 0 ? (int) ((health / maxHealth) * 100) : 0;
            healthText = " [" + percent + "%]";

            float ratio = MathHelper.clamp(maxHealth > 0 ? health / maxHealth : 0, 0.0f, 1.0f);
            int r, g;
            if (ratio > 0.5f) {
                r = MathHelper.lerp((ratio - 0.5f) * 2f, 255, 85);
                g = MathHelper.lerp((ratio - 0.5f) * 2f, 255, 255);
            } else {
                r = MathHelper.lerp(ratio * 2f, 255, 255);
                g = MathHelper.lerp(ratio * 2f, 85, 255);
            }
            healthColor = 0xFF000000 | (r << 16) | (g << 8) | 85;
        }

        String fullTag = name + healthText;
        int cx = (int) label.screenX;
        int cy = (int) label.screenY;
        int width = tr.getWidth(fullTag);
        int nameWidth = tr.getWidth(name);
        int textHeight = tr.fontHeight;
        int halfWidth = width / 2;

        context.fill(cx - halfWidth - 2, cy - textHeight - 2, cx + halfWidth + 2, cy + 2, 0x90000000);

        context.drawText(tr, name, cx - halfWidth, cy - textHeight, 0xFFFFFFFF, true);
        if (!healthText.isEmpty()) {
            context.drawText(tr, healthText, cx - halfWidth + nameWidth, cy - textHeight, healthColor, true);
        }

        if (showIcons.isEnabled() && entity instanceof LivingEntity living) {
            drawItemRow(context, living, cx, cy - textHeight - (int)(SCALED_ICON_SIZE * 0.7));
        }
    }

    private static final float ITEM_ICON_SCALE = 0.7f;
    private static final int SCALED_ICON_SIZE = (int) (16 * ITEM_ICON_SCALE);

    private void drawItemLabel(DrawContext context, ItemEntity itemEntity, EntityLabel label) {
        ItemStack stack = itemEntity.getStack();
        if (stack.isEmpty()) return;

        TextRenderer tr = mc.textRenderer;
        String displayName = stack.getName().getString();
        String text = stack.getCount() > 1 ? displayName + " x" + stack.getCount() : displayName;

        int cx = (int) label.screenX;
        int cy = (int) label.screenY;
        int textHeight = tr.fontHeight;
        int textWidth = tr.getWidth(text);
        int totalWidth = SCALED_ICON_SIZE + 4 + textWidth;
        int startX = cx - totalWidth / 2;

        context.fill(startX - 2, cy - textHeight - 2, startX + totalWidth + 2, cy + 2, 0x90000000);

        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.scale(ITEM_ICON_SCALE, ITEM_ICON_SCALE);
        context.drawItemWithoutEntity(stack, (int) (startX / ITEM_ICON_SCALE), (int) ((cy - textHeight - 2) / ITEM_ICON_SCALE));
        matrices.popMatrix();

        context.drawText(tr, text, startX + SCALED_ICON_SIZE + 4, cy - textHeight, 0xFFFFFFFF, true);
    }

    private void drawSpawnerLabel(DrawContext context, SpawnerLabel label) {
        TextRenderer tr = mc.textRenderer;
        String text = label.mobName + " Spawner";

        int cx = (int) label.screenX;
        int cy = (int) label.screenY;
        int textHeight = tr.fontHeight;
        int textWidth = tr.getWidth(text);
        int totalWidth = SCALED_ICON_SIZE + 4 + textWidth;
        int startX = cx - totalWidth / 2;

        context.fill(startX - 2, cy - textHeight - 2, startX + totalWidth + 2, cy + 2, 0x90000000);

        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.scale(ITEM_ICON_SCALE, ITEM_ICON_SCALE);
        context.drawItemWithoutEntity(new ItemStack(Items.SPAWNER), (int) (startX / ITEM_ICON_SCALE), (int) ((cy - textHeight - 2) / ITEM_ICON_SCALE));
        matrices.popMatrix();

        context.drawText(tr, text, startX + SCALED_ICON_SIZE + 4, cy - textHeight, 0xFFFFFFFF, true);
    }

    private void drawItemRow(DrawContext context, LivingEntity entity, int centerX, int y) {
        List<ItemStack> stacks = new ArrayList<>();
        addIfNotEmpty(stacks, entity.getOffHandStack());
        addIfNotEmpty(stacks, entity.getEquippedStack(EquipmentSlot.FEET));
        addIfNotEmpty(stacks, entity.getEquippedStack(EquipmentSlot.LEGS));
        addIfNotEmpty(stacks, entity.getEquippedStack(EquipmentSlot.CHEST));
        addIfNotEmpty(stacks, entity.getEquippedStack(EquipmentSlot.HEAD));
        addIfNotEmpty(stacks, entity.getMainHandStack());

        if (stacks.isEmpty()) return;

        int spacing = SCALED_ICON_SIZE + 2;
        int totalWidth = (stacks.size() - 1) * spacing;
        int startX = centerX - totalWidth / 2;

        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.scale(ITEM_ICON_SCALE, ITEM_ICON_SCALE);
        for (int i = 0; i < stacks.size(); i++) {
            int x = startX + i * spacing;
            context.drawItemWithoutEntity(stacks.get(i), (int) ((x - SCALED_ICON_SIZE / 2) / ITEM_ICON_SCALE), (int) ((y - SCALED_ICON_SIZE / 2) / ITEM_ICON_SCALE));
        }
        matrices.popMatrix();
    }

    private void scanForSpawners() {
        spawnerPositions.clear();
        if (mc.world == null || mc.player == null) return;

        int viewDistance = mc.options.getViewDistance().getValue();
        int playerChunkX = mc.player.getBlockX() >> 4;
        int playerChunkZ = mc.player.getBlockZ() >> 4;

        for (int cx = playerChunkX - viewDistance; cx <= playerChunkX + viewDistance; cx++) {
            for (int cz = playerChunkZ - viewDistance; cz <= playerChunkZ + viewDistance; cz++) {
                WorldChunk chunk = mc.world.getChunkManager().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;

                for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                    if (entry.getValue() instanceof MobSpawnerBlockEntity) {
                        spawnerPositions.add(entry.getKey().toImmutable());
                    }
                }
            }
        }
    }

    private static void addIfNotEmpty(List<ItemStack> list, ItemStack stack) {
        if (stack != null && !stack.isEmpty()) list.add(stack);
    }

    private record EntityLabel(Entity entity, double screenX, double screenY, double distance) {
    }

    private record SpawnerLabel(String mobName, double screenX, double screenY, double distance) {
    }
}
