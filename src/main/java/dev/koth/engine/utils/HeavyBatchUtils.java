/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HeavyBatchUtils {
    public static boolean canRunSide(Kind kind) {
        return kind == Kind.GROUND_SIDE_RUN || kind == Kind.WALKING_SIDE_RUN || kind == Kind.LOWER_LEVEL_SIDE_RUN || kind == Kind.DIRECTIONAL_ROW_RUN || kind == Kind.CONTAINER_ROW_RUN;
    }

    public static Candidate buildContinuousRunCandidate(Kind kind, long rootValue, int rootBound, int rootValue2, double pilotRenderLimit, boolean rootFlag, int rocketsBuyBound, int rootBound3) {
        int maxSlippery = Math.max(1, rootBound);
        int rootValue4 = 2 + (int)Math.round((6.0 * (double)Math.max(0, rocketsBuyBound) + 8.0 * (double)Math.max(0, rootBound3)) / (double)maxSlippery);
        return new Candidate(kind, rootValue, rootValue2, rootBound, rootBound, 1.0, rootValue4, 0, 0, 0, rootFlag ? 4 : 0, (int)Math.round(pilotRenderLimit), rootFlag ? 0.1 : 0.05, 10, kind.name().toLowerCase(Locale.ROOT) + "_continuous");
    }

    public static Candidate buildAccessHeavyCandidate(long heavyAccessValue, int heavyAccessValue2, int heavyAccessBound, double apiPutBound, double pilotRenderLimit, double heavyAccessBound3) {
        return new Candidate(Kind.ACCESS_PLATFORM_RUN, heavyAccessValue, Math.max(0, heavyAccessBound), heavyAccessValue2, Math.max(1.0, apiPutBound), 2.0, 3, 0, 4, 0, 0, (int)Math.round(pilotRenderLimit), Math.max(0.0, heavyAccessBound3), 0, "access_heavy");
    }

    private HeavyBatchUtils() {
    }

    public static Candidate buildSimpleRunCandidate(Kind kind, long heavyBatchValue, int rootBound, int heavyBatchValue3, double pilotRenderLimit, boolean heavyBatchFlag) {
        return HeavyBatchUtils.buildContinuousRunCandidate(kind, heavyBatchValue, rootBound, heavyBatchValue3, pilotRenderLimit, heavyBatchFlag, 0, 0);
    }

    public static Candidate buildStaticStandBatchCandidate(long batchStaticValue, int batchStaticValue2, int batchStaticValue3, double pilotRenderLimit) {
        return new Candidate(Kind.STATIC_STAND_BATCH, batchStaticValue, batchStaticValue3, batchStaticValue2, batchStaticValue2, batchStaticValue2, 4, 0, (int)Math.round(pilotRenderLimit), 0, 0, 3, 0.05, 0, "static_stand_batch");
    }

    public static Decision chooseBestCandidate(List<Candidate> list) {
        ArrayList<Candidate> arrayList = new ArrayList<Candidate>();
        for (Candidate candidate : list) {
            if (candidate == null || candidate.expectedPlacements() <= 0) continue;
            arrayList.add(candidate);
        }
        if (arrayList.isEmpty()) {
            return new Decision(null, arrayList, 0.0, "no_candidate");
        }
        Candidate candidate2 = null;
        double candidatePlacementsValue = -1.0;
        for (Candidate candidate : arrayList) {
            double placementsExpected;
            if (HeavyBatchUtils.canRunSide(candidate.kind()) && candidate.expectedPlacements() < 3 || !((placementsExpected = candidate.getPlacementsPerSecond()) > candidatePlacementsValue)) continue;
            candidatePlacementsValue = placementsExpected;
            candidate2 = candidate;
        }
        if (candidate2 == null) {
            candidate2 = arrayList.get(0);
            double placementsPerSecond = candidate2.getPlacementsPerSecond();
            for (Candidate candidate : arrayList) {
                if (!(candidate.getPlacementsPerSecond() > placementsPerSecond)) continue;
                candidate2 = candidate;
                placementsPerSecond = candidate.getPlacementsPerSecond();
            }
        }
        Candidate candidate5 = null;
        for (Candidate candidate6 : arrayList) {
            if (HeavyBatchUtils.canRunSide(candidate6.kind()) || candidate5 != null && !(candidate6.getPlacementsPerSecond() > candidate5.getPlacementsPerSecond())) continue;
            candidate5 = candidate6;
        }
        if (HeavyBatchUtils.canRunSide(candidate2.kind()) && candidate5 != null && candidate2.getPlacementsPerSecond() < candidate5.getPlacementsPerSecond() * 1.15) {
            return new Decision(candidate5, arrayList, 0.0, "walking_run_within_margin_of_" + String.valueOf((Object)candidate5.kind()));
        }
        double d = 0.0;
        for (Candidate candidate7 : arrayList) {
            if (candidate7 == candidate2) continue;
            d = Math.max(d, candidate7.getPlacementsPerSecond());
        }
        double d2 = d <= 0.0 ? 0.0 : Math.max(0.0, (double)candidate2.expectedPlacements() / d * 20.0 - candidate2.getPredictedTicks());
        return new Decision(candidate2, arrayList, d2, candidate2.reason());
    }

    public static Candidate buildDeckEdgeRunCandidate(long deckRunValue, int deckRunValue2, int deckRunValue3, double d, double deckRunBound, double pilotRenderLimit, double deckRunValue6, int deckRunValue7) {
        return new Candidate(Kind.DECK_RUN, deckRunValue, deckRunValue3, deckRunValue2, 4.0, Math.max(0.5, deckRunBound), deckRunValue7, 0, (int)Math.round(d), (int)Math.round(pilotRenderLimit), 0, (int)Math.round(deckRunValue6), 0.05, 20, "deck_edge_run");
    }

    public static enum Kind {
        GROUND_SIDE_RUN,
        WALKING_SIDE_RUN,
        LOWER_LEVEL_SIDE_RUN,
        DIRECTIONAL_ROW_RUN,
        CONTAINER_ROW_RUN,
        DECK_RUN,
        STATIC_STAND_BATCH,
        FROM_ABOVE_RUN,
        ACCESS_PLATFORM_RUN;

    }

    public record Candidate(Kind kind, long clusterKey, int entryTravelTicks, int expectedPlacements, double placementsPerStand, double placementsPerMove, int rotationCostTicks, int inventorySwitchCostTicks, int precisePoseCostTicks, int crouchCostTicks, int surfacePhysicsCostTicks, int serverConfirmationCostTicks, double expectedFailureRisk, int exitCostTicks, String reason) {
        public double getPlacementsPerSecond() {
            double placementsTicks = this.getPredictedTicks();
            return !(placementsTicks <= 0.0) && this.expectedPlacements > 0 ? (double)this.expectedPlacements / (placementsTicks / 20.0) : 0.0;
        }

        public double getPredictedTicks() {
            double placementsTicksFactor = this.precisePoseCostTicks + this.crouchCostTicks + this.surfacePhysicsCostTicks + this.serverConfirmationCostTicks + this.rotationCostTicks;
            double placementsTicksValue = this.placementsPerMove <= 0.0 ? (double)this.expectedPlacements : Math.ceil((double)this.expectedPlacements / this.placementsPerMove);
            double placementsTicksValue2 = this.placementsPerStand <= 0.0 ? (double)this.expectedPlacements : Math.ceil((double)this.expectedPlacements / this.placementsPerStand);
            double placementsTicksFactor2 = (double)(this.entryTravelTicks + this.exitCostTicks) + (double)this.expectedPlacements * placementsTicksFactor + (double)this.inventorySwitchCostTicks + placementsTicksValue * 6.0 + placementsTicksValue2 * 30.0;
            return placementsTicksFactor2 * (1.0 + Math.max(0.0, this.expectedFailureRisk));
        }
    }

    public record Decision(Candidate selected, List<Candidate> candidates, double ticksSaved, String reason) {
        public String describeDecision() {
            StringBuilder stringBuilder = new StringBuilder();
            for (Candidate candidate : this.candidates) {
                if (stringBuilder.length() > 0) {
                    stringBuilder.append(',');
                }
                stringBuilder.append((Object)candidate.kind()).append('(').append(candidate.expectedPlacements()).append('/').append(String.format(Locale.ROOT, "%.0ft/%.2fbps", candidate.getPredictedTicks(), candidate.getPlacementsPerSecond())).append(')');
            }
            return "candidateStrategies=" + String.valueOf(stringBuilder) + " selected=" + String.valueOf(this.selected == null ? "NONE" : this.selected.kind()) + " expectedPlacements=" + (this.selected == null ? 0 : this.selected.expectedPlacements()) + String.format(Locale.ROOT, " predictedTicks=%.0f expectedBps=%.2f ticksSaved=%.0f", this.selected == null ? 0.0 : this.selected.getPredictedTicks(), this.selected == null ? 0.0 : this.selected.getPlacementsPerSecond(), this.ticksSaved) + " reason=" + this.reason;
        }
    }
}

