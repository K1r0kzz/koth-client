/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.visuals;

import dev.koth.engine.KothEngine;
import dev.koth.engine.categories.visuals.ShowHUD;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.TickProgress;
import dev.koth.engine.inventory.DrawMatricesUtils;
import dev.koth.engine.inventory.ItemList;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.render.VectorDotUtils;
import dev.koth.engine.render.VertexBuilderUtils;
import dev.koth.engine.render.VertexConsumerUtilsVector;
import dev.koth.engine.render.VertexTexturePeek;
import dev.koth.engine.utils.IconsPngType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public class LootESP
extends Module {
    private final BooleanSetting booleanBase;
    private final BooleanSetting tracers;
    private final BooleanSetting groupStacks;
    private final ItemList itemList;
    private final List<Mark> labelDropItems;
    private long lastNanoTime = 0L;
    private final IntegerSetting integerHelper;
    private final BooleanSetting showDistance;
    private final IntegerSetting boxAlpha;
    private final BooleanSetting onlyValuable;
    private final BooleanSetting boxes = new BooleanSetting("Boxes", "Draw an outline box around each drop (off = labels only)", false);
    private final IntegerSetting lineWidth;
    private final EnumSetting enumHelper = new EnumSetting("Mode", "Box style", "Corner ESP", "Corner ESP", "Normal ESP");
    private final Map<Integer, Float> mergeTracersMap;

    private static float getAmount(float lootEspLimit) {
        return lootEspLimit < 0.0f ? 0.0f : (lootEspLimit > 1.0f ? 1.0f : lootEspLimit);
    }

    private static void handle(Matrix4f matrix, float lootEspValue, float deltaY, float lootEspValue3, float lootEspValue4, float f5, float amountForDouble, int n2, float blockOverlayValue) {
        float lootEspValue9 = (lootEspValue4 - lootEspValue) * 0.28f;
        float lootEspValue10 = (f5 - deltaY) * 0.28f;
        float lootEspValue11 = (amountForDouble - lootEspValue3) * 0.28f;
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue, deltaY, lootEspValue3, lootEspValue9, lootEspValue10, lootEspValue11, n2, blockOverlayValue);
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue4, deltaY, lootEspValue3, -lootEspValue9, lootEspValue10, lootEspValue11, n2, blockOverlayValue);
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue4, deltaY, amountForDouble, -lootEspValue9, lootEspValue10, -lootEspValue11, n2, blockOverlayValue);
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue, deltaY, amountForDouble, lootEspValue9, lootEspValue10, -lootEspValue11, n2, blockOverlayValue);
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue, f5, lootEspValue3, lootEspValue9, -lootEspValue10, lootEspValue11, n2, blockOverlayValue);
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue4, f5, lootEspValue3, -lootEspValue9, -lootEspValue10, lootEspValue11, n2, blockOverlayValue);
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue4, f5, amountForDouble, -lootEspValue9, -lootEspValue10, -lootEspValue11, n2, blockOverlayValue);
        LootESP.handleForMatrix4fFloat(matrix, lootEspValue, f5, amountForDouble, lootEspValue9, -lootEspValue10, -lootEspValue11, n2, blockOverlayValue);
    }

    private boolean canFlag(ItemStack stack) {
        return this.itemList.isContains(stack.getItem());
    }

    @Override
    public void onRender3D(QueueCommand queueCommand) {
        this.labelDropItems.clear();
        if (LootESP.mc.world != null && LootESP.mc.player != null) {
            Camera camera = LootESP.mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            float tickProgress = queueCommand.tickProgress;
            float lootEspValue = this.integerHelper.getValue();
            boolean equals = this.enumHelper.getCurrentOption().equals("Normal ESP");
            float blockOverlayValue = this.lineWidth.getValue();
            float lootEspLimit = (float)this.boxAlpha.getValue() / 100.0f;
            for (Entity entity : LootESP.mc.world.getEntities()) {
                double lerp3;
                double lootEspFactor3;
                double lerp2;
                double lootEspFactor2;
                double lerp;
                double lootEspFactor;
                double distance;
                ItemEntity itemEntity;
                ItemStack stack;
                if (!(entity instanceof ItemEntity) || (stack = (itemEntity = (ItemEntity)entity).getStack()) == null || stack.isEmpty() || this.onlyValuable.isEnabled() && !this.canFlag(stack) || (distance = Math.sqrt((lootEspFactor = (lerp = MathHelper.lerp((double)tickProgress, (double)itemEntity.lastX, (double)itemEntity.getX())) - cameraPos.x) * lootEspFactor + (lootEspFactor2 = (lerp2 = MathHelper.lerp((double)tickProgress, (double)itemEntity.lastY, (double)itemEntity.getY())) - cameraPos.y) * lootEspFactor2 + (lootEspFactor3 = (lerp3 = MathHelper.lerp((double)tickProgress, (double)itemEntity.lastZ, (double)itemEntity.getZ())) - cameraPos.z) * lootEspFactor3)) > (double)lootEspValue) continue;
                float lootEspValue3 = LootESP.getAmount((float)(((double)lootEspValue - distance) / 8.0));
                this.labelDropItems.add(new Mark(itemEntity, stack, lerp, lerp2, lerp3, distance, this.getRarityUncommon(stack), lootEspValue3));
            }
            if (!this.labelDropItems.isEmpty()) {
                boolean booleanValue = this.boxes.isEnabled();
                boolean enabled = this.tracers.isEnabled();
                if (booleanValue || enabled) {
                    Matrix4f positionMatrix = queueCommand.matrices.peek().getPositionMatrix();
                    for (Mark mark : this.labelDropItems) {
                        float height = mark.entity.getHeight();
                        if (booleanValue) {
                            float widthScaled = mark.entity.getWidth() / 2.0f;
                            float vertexBuilderValue = (float)(mark.x - (double)widthScaled - cameraPos.x);
                            float deltaY = (float)(mark.y - cameraPos.y);
                            float lootEspValue5 = (float)(mark.z - (double)widthScaled - cameraPos.z);
                            float vertexColorValue = (float)(mark.x + (double)widthScaled - cameraPos.x);
                            float f5 = (float)(mark.y + (double)height - cameraPos.y);
                            float amountForDouble = (float)(mark.z + (double)widthScaled - cameraPos.z);
                            int n2 = LootESP.getValue(mark.color, 0.78f * mark.fade);
                            if (lootEspLimit > 0.001f) {
                                int color = mark.color;
                                VertexBuilderUtils.handle(positionMatrix, vertexBuilderValue, deltaY, lootEspValue5, vertexColorValue, f5, amountForDouble, (float)(color >> 16 & 0xFF) / 255.0f, (float)(color >> 8 & 0xFF) / 255.0f, (float)(color & 0xFF) / 255.0f, lootEspLimit * mark.fade);
                            }
                            if (equals) {
                                VertexBuilderUtils.handle(positionMatrix, vertexBuilderValue, deltaY, lootEspValue5, vertexColorValue, f5, amountForDouble, n2, blockOverlayValue);
                            } else {
                                LootESP.handle(positionMatrix, vertexBuilderValue, deltaY, lootEspValue5, vertexColorValue, f5, amountForDouble, n2, blockOverlayValue);
                            }
                        }
                        if (!enabled) continue;
                        VectorDotUtils.handle(mark.x, mark.y + (double)height * 0.5, mark.z, LootESP.getValue(mark.color, 0.22f * mark.fade), LootESP.getValue(mark.color, 0.7f * mark.fade), 1.0f);
                    }
                    VertexBuilderUtils.updateDrawImmediate();
                }
            }
        }
    }

    private static int getValue(int lootEspValue, float lootEspBound) {
        int round = Math.round(Math.max(0.0f, Math.min(1.0f, lootEspBound)) * 255.0f);
        return round << 24 | lootEspValue & 0xFFFFFF;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderMatricesAmount(DrawContext context, VertexTexturePeek vertexTexturePeek, Label label, float matricesDivisor, float matricesValue) {
        Vec3d windowFramebuffer = VertexConsumerUtilsVector.getWindowFramebuffer(new Vec3d(label.labelAmount, label.matricesAmount + 0.34, label.posZ));
        if (windowFramebuffer != null && !(windowFramebuffer.z <= 0.0) && !(windowFramebuffer.z >= 1.0)) {
            float matricesValue2 = (float)(windowFramebuffer.x / (double)matricesDivisor);
            float matricesValue3 = (float)(windowFramebuffer.y / (double)matricesDivisor);
            float clamp = MathHelper.clamp((float)(1.12f - (float)label.distance / 56.0f), (float)0.72f, (float)1.0f);
            float materialFactor = 18.0f * clamp;
            float matricesValue5 = 7.0f * clamp;
            float matricesValue6 = 10.0f * clamp;
            float matricesValue7 = 4.0f * clamp;
            float kothengineValue = 11.0f * clamp;
            float kothLicenseLimit = 5.0f * clamp;
            String matricesText = label.itemStack.getName().getString();
            String matricesText2 = label.matricesValue > 1 ? " x" + label.matricesValue : "";
            String kothengineText = this.showDistance.isEnabled() ? "  " + Math.round(label.distance) + "m" : "";
            float kothengineAmounts = vertexTexturePeek.getKothengineAmounts(matricesText, kothengineValue);
            float kothengineAmounts2 = vertexTexturePeek.getKothengineAmounts(matricesText2, kothengineValue);
            float kothengineAmounts3 = vertexTexturePeek.getKothengineAmounts(kothengineText, kothengineValue);
            float matricesValue10 = matricesValue5 + matricesValue6 + matricesValue7 + kothengineAmounts + kothengineAmounts2 + kothengineAmounts3 + matricesValue5;
            float matrixPeekValue = matricesValue2 - matricesValue10 / 2.0f;
            float deltaVar = matricesValue3 - materialFactor;
            float matricesFactor = 1.0f - (1.0f - matricesValue) * (1.0f - matricesValue) * (1.0f - matricesValue);
            float matricesLimit = label.fadeAlpha * matricesFactor;
            if (!(matricesLimit < 0.02f)) {
                float panelOverlay = KothRoundedUtils.getPanelOverlay(matricesLimit);
                try {
                    MatrixPeekUtilsRender.renderForDrawContextFloat(context, matrixPeekValue, deltaVar, matricesValue10, materialFactor, kothLicenseLimit, -233499369, 0x24FFFFFF);
                    if (matricesLimit > 0.5f) {
                        context.getMatrices().pushMatrix();
                        context.getMatrices().scale(matricesDivisor, matricesDivisor);
                        context.getMatrices().translate(matrixPeekValue + matricesValue5, deltaVar + (materialFactor - matricesValue6) / 2.0f);
                        context.getMatrices().scale(matricesValue6 / 16.0f, matricesValue6 / 16.0f);
                        DrawMatricesUtils.renderMatricesMatrix(context, label.itemStack, 0, 0, 16);
                        context.getMatrices().popMatrix();
                    }
                    float peekEndValue = matrixPeekValue + matricesValue5 + matricesValue6 + matricesValue7;
                    float matricesValue13 = deltaVar + (materialFactor - vertexTexturePeek.getAmountForFloat(kothengineValue)) / 2.0f;
                    vertexTexturePeek.handlePeekEnd(matricesText, peekEndValue, matricesValue13, label.labelColor, kothengineValue);
                    float matricesTotal = peekEndValue + kothengineAmounts;
                    if (!matricesText2.isEmpty()) {
                        vertexTexturePeek.handlePeekEnd(matricesText2, matricesTotal, matricesValue13, -6645087, kothengineValue);
                        matricesTotal += kothengineAmounts2;
                    }
                    if (!kothengineText.isEmpty()) {
                        vertexTexturePeek.handlePeekEnd(kothengineText, matricesTotal, matricesValue13, -6645087, kothengineValue);
                    }
                } finally {
                    KothRoundedUtils.handlePanelOverlay(panelOverlay);
                }
            }
        }
    }

    private static void handleForMatrix4fFloat(Matrix4f matrix, float lootEspValue, float y, float amountForDouble, float lootEspValue4, float lootEspValue5, float lootEspValue6, int playerValue, float z22) {
        VertexBuilderUtils.handleForMatrix4fFloat(matrix, lootEspValue, y, amountForDouble, lootEspValue + lootEspValue4, y, amountForDouble, playerValue, z22);
        VertexBuilderUtils.handleForMatrix4fFloat(matrix, lootEspValue, y, amountForDouble, lootEspValue, y + lootEspValue5, amountForDouble, playerValue, z22);
        VertexBuilderUtils.handleForMatrix4fFloat(matrix, lootEspValue, y, amountForDouble, lootEspValue, y, amountForDouble + lootEspValue6, playerValue, z22);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void onRender2D(TickProgress tickProgress) {
        if (this.booleanBase.isEnabled() && !this.labelDropItems.isEmpty() && LootESP.mc.world != null && LootESP.mc.player != null && LootESP.mc.currentScreen == null) {
            VertexTexturePeek regular;
            boolean lootEspFlag;
            DrawContext drawContext = tickProgress.drawContext;
            long nanoTime = System.nanoTime();
            float lootEspValue = this.lastNanoTime == 0L ? 0.016f : Math.min(0.1f, (float)(nanoTime - this.lastNanoTime) / 1.0E9f);
            this.lastNanoTime = nanoTime;
            ArrayList<Label> arrayList = new ArrayList<Label>();
            for (Mark mark : this.labelDropItems) {
                Label label = null;
                if (this.groupStacks.isEnabled()) {
                    for (Label label2 : arrayList) {
                        if (label2.itemStack.getItem() != mark.stack.getItem() || label2.labelColor != mark.color) continue;
                        double lootEspFactor = label2.labelAmount - mark.x;
                        double lootEspFactor2 = label2.posZ - mark.z;
                        double spotValue = label2.matricesAmount - mark.y;
                        if (!(lootEspFactor * lootEspFactor + lootEspFactor2 * lootEspFactor2 <= 2.25) || !(Math.abs(spotValue) <= 1.25)) continue;
                        label = label2;
                        break;
                    }
                }
                if (label == null) {
                    label = new Label();
                    label.itemStack = mark.stack;
                    label.labelColor = mark.color;
                    label.labelAmount = mark.x;
                    label.matricesAmount = mark.y;
                    label.posZ = mark.z;
                    label.distance = mark.dist;
                    label.matricesValue = 0;
                    label.entityId = mark.entity.getId();
                    label.fadeAlpha = mark.fade;
                    arrayList.add(label);
                }
                label.matricesValue += mark.stack.getCount();
                if (mark.y > label.matricesAmount) {
                    label.matricesAmount = mark.y;
                }
                if (mark.dist < label.distance) {
                    label.distance = mark.dist;
                }
                if (mark.entity.getId() < label.entityId) {
                    label.entityId = mark.entity.getId();
                }
                if (!(mark.fade > label.fadeAlpha)) continue;
                label.fadeAlpha = mark.fade;
            }
            arrayList.sort((obj, obj2) -> Double.compare(((Label)obj2).distance, ((Label)obj).distance));
            HashMap<Integer, Float> hashMap = new HashMap<Integer, Float>();
            for (Label label3 : arrayList) {
                float orDefault = this.mergeTracersMap.getOrDefault(label3.entityId, Float.valueOf(0.0f)).floatValue();
                hashMap.put(label3.entityId, Float.valueOf(Math.min(1.0f, orDefault + lootEspValue / 0.16f)));
            }
            this.mergeTracersMap.clear();
            this.mergeTracersMap.putAll(hashMap);
            MatrixStack matrixStack = new MatrixStack();
            KothEngine.fontManager.setMatrixStack(matrixStack);
            MatrixPeekUtilsRender.handleMatrixStack(matrixStack);
            double scaleFactor = mc.getWindow().getScaleFactor();
            int calculateScaleFactor = mc.getWindow().calculateScaleFactor(ShowHUD.getMax(mc), mc.forcesUnicodeFont());
            float lootEspDivisor = (float)((double)calculateScaleFactor / scaleFactor);
            boolean bl = lootEspFlag = Math.abs(lootEspDivisor - 1.0f) > 1.0E-4f;
            if (lootEspFlag) {
                KothRoundedUtils.scaledWidth = Math.round((float)mc.getWindow().getScaledWidth() / lootEspDivisor);
                KothRoundedUtils.scaledHeight = Math.round((float)mc.getWindow().getScaledHeight() / lootEspDivisor);
            }
            VertexTexturePeek vertexTexturePeek = (regular = VertexTexturePeek.getRegular()).isKothengineFlag() ? regular : VertexTexturePeek.getSuisse();
            try {
                if (!vertexTexturePeek.isKothengineFlag()) {
                    return;
                }
                for (Label label4 : arrayList) {
                    this.renderMatricesAmount(drawContext, vertexTexturePeek, label4, lootEspDivisor, this.mergeTracersMap.getOrDefault(label4.entityId, Float.valueOf(1.0f)).floatValue());
                }
            } finally {
                if (lootEspFlag) {
                    KothRoundedUtils.scaledWidth = 0.0f;
                    KothRoundedUtils.scaledHeight = 0.0f;
                }
            }
        }
    }

    public LootESP() {
        super("LootESP", IconsPngType.VISUAL);
        this.lineWidth = new IntegerSetting("Line Width", "Box line width (px)", 1, 1, 4);
        this.boxAlpha = new IntegerSetting("Box Alpha", "Box fill opacity (%)", 10, 0, 60, 5);
        this.integerHelper = new IntegerSetting("Max Distance", "Only mark drops within this many blocks (they fade out near the limit)", 64, 16, 128, 8);
        this.onlyValuable = new BooleanSetting("Only Valuable", "Only mark items in the Valuable Items list", false);
        this.itemList = new ItemList("Valuable Items", "Items that count as valuable: drawn in gold, and the only ones shown while Only Valuable is on", List.of(Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, Items.MACE, Items.TRIDENT, Items.TOTEM_OF_UNDYING, Items.ELYTRA, Items.ENCHANTED_GOLDEN_APPLE));
        this.booleanBase = new BooleanSetting("Show Name", "Label above the drop: icon, name and count", true);
        this.showDistance = new BooleanSetting("Show Distance", "Distance in blocks on the label", false);
        this.groupStacks = new BooleanSetting("Group Stacks", "Merge nearby drops of the same item into one label", true);
        this.tracers = new BooleanSetting("Tracers", "Line from the crosshair to each drop", false);
        this.labelDropItems = new ArrayList<Mark>();
        this.mergeTracersMap = new HashMap<Integer, Float>();
        this.addSettings(this.booleanBase, this.showDistance, this.groupStacks, this.boxes, this.enumHelper, this.lineWidth, this.boxAlpha, this.integerHelper, this.onlyValuable, this.itemList, this.tracers);
    }

    private int getRarityUncommon(ItemStack stack) {
        if (this.canFlag(stack)) {
            return -667076;
        }
        Rarity rarity = stack.getRarity();
        if (rarity == Rarity.UNCOMMON) {
            return -8090;
        }
        if (rarity == Rarity.RARE) {
            return -10690049;
        }
        return rarity == Rarity.EPIC ? -2519809 : -1;
    }

    private record Mark(ItemEntity entity, ItemStack stack, double x, double y, double z, double dist, int color, float fade) {
    }

    private static final class Label {
        double distance;
        int labelColor;
        int matricesValue;
        double matricesAmount;
        double labelAmount;
        ItemStack itemStack;
        int entityId;
        double posZ;
        float fadeAlpha;

        private Label() {
        }
    }
}

