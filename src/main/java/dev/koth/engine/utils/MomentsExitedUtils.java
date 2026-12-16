/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.EffectiveLowestData;
import dev.koth.engine.utils.FloorBuildPlanner;
import dev.koth.engine.utils.ProofSupportUtils;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

public final class MomentsExitedUtils {
    public static Decision getDataForProbeEffectiveLowestData(FloorBuildPlanner.Probe probe, EffectiveLowestData effectiveLowestData, int momentsExitedValue, int j, int remainingLimit, int momentsExitedValue4, Stats stats, boolean momentsExitedFlag, boolean momentsExitedFlag2, boolean momentsExitedFlag3, boolean momentsExitedFlag4) {
        return MomentsExitedUtils.getDataDecision(probe, effectiveLowestData, momentsExitedValue, j, remainingLimit, momentsExitedValue4, stats, momentsExitedFlag, momentsExitedFlag2, momentsExitedFlag3, deck -> momentsExitedFlag4);
    }

    public static Decision getDataForProbeEffectiveLowestDataInt(FloorBuildPlanner.Probe probe, EffectiveLowestData effectiveLowestData, int momentsExitedValue, int j, int remainingLimit, int momentsExitedValue4, Stats stats, boolean momentsExitedFlag, boolean momentsExitedFlag2, boolean momentsExitedFlag3, Function<FloorBuildPlanner.Deck, Reject> function) {
        Decision remainingMoments = MomentsExitedUtils.getRemainingMoments(probe, effectiveLowestData, momentsExitedValue, j, remainingLimit, momentsExitedValue4, stats, momentsExitedFlag, momentsExitedFlag2, momentsExitedFlag3, function);
        if (stats != null) {
            stats.handleProbesActivations(remainingMoments);
        }
        return remainingMoments;
    }

    private static Decision getRemainingMoments(FloorBuildPlanner.Probe probe, EffectiveLowestData effectiveLowestData, int remainingMomentsValue, int j, int remainingLimit, int remainingMomentsValue4, Stats stats, boolean remainingMomentsFlag, boolean remainingMomentsFlag2, boolean remainingMomentsFlag3, Function<FloorBuildPlanner.Deck, Reject> function) {
        List<Object> list;
        if (!remainingMomentsFlag) {
            return new Decision(Reject.SETTING_DISABLED, Integer.MIN_VALUE, null, null, "Deck Mode off");
        }
        if (remainingMomentsFlag2) {
            return new Decision(Reject.ALREADY_OWNED_BY_OTHER_MISSION, Integer.MIN_VALUE, null, null, "completion mission owns scheduling");
        }
        List list2 = list = effectiveLowestData == null ? (List)List.of() : (List)effectiveLowestData.getEffectiveLowest();
        if (list.isEmpty()) {
            return new Decision(Reject.NO_ELIGIBLE_LAYER, Integer.MIN_VALUE, null, null, "horizon unresolved");
        }
        FloorBuildPlanner.ProbeResult probeResult = null;
        int minValue = Integer.MIN_VALUE;
        int remainingMomentsLimit6 = -1;
        FloorBuildPlanner.ProbeResult chooseRemaining2 = null;
        int minValue7 = Integer.MIN_VALUE;
        Iterator iterator = list.iterator();
        while (iterator.hasNext()) {
            int remainingValue = (Integer)iterator.next();
            FloorBuildPlanner.ProbeResult chooseRemaining = FloorBuildPlanner.scanLayerForBestDeck(probe, remainingValue, remainingMomentsValue, j, remainingLimit, remainingMomentsValue4);
            if (chooseRemaining.deck != null && chooseRemaining.deck.hasEnoughEdgeFrontiers()) {
                int remainingMomentsLimit;
                if (stats != null) {
                    ++stats.candidates;
                }
                if ((remainingMomentsLimit = chooseRemaining.deck.getFrontierCount() * 4 + Math.min(chooseRemaining.deck.connectedExtraCount, 400)) > remainingMomentsLimit6) {
                    remainingMomentsLimit6 = remainingMomentsLimit;
                    probeResult = chooseRemaining;
                    minValue = remainingValue;
                }
            }
            if (chooseRemaining2 != null && MomentsExitedUtils.getRemainingFloor(chooseRemaining) <= MomentsExitedUtils.getRemainingFloor(chooseRemaining2)) continue;
            chooseRemaining2 = chooseRemaining;
            minValue7 = remainingValue;
        }
        if (probeResult == null) {
            Reject reject = chooseRemaining2.builtFloorCells == 0 ? Reject.NO_BUILT_SEED : (chooseRemaining2.headroomFloorCells == 0 ? Reject.NO_HEADROOM_NOW : (chooseRemaining2.deck == null ? Reject.NO_BUILT_SEED : (chooseRemaining2.deck.getFrontierCount() == 0 ? Reject.NO_CONNECTED_FRONTIER : Reject.TOO_LITTLE_REMAINING)));
            return new Decision(reject, minValue7, null, chooseRemaining2, "layer " + minValue7 + ": " + chooseRemaining2.formatBuiltFloor());
        }
        if (remainingMomentsFlag3) {
            return new Decision(Reject.RECENT_EXIT, minValue, null, probeResult, "exited moments ago");
        }
        if (!probeResult.deck.containsCell(ProofSupportUtils.getTime(remainingMomentsValue, effectiveLowestData.playerFeetY(), j))) {
            Reject apply = function.apply(probeResult.deck);
            if (apply == null) {
                apply = Reject.NONE;
            }
            if (apply == Reject.ENTRY_PROOF_SEARCH) {
                return new Decision(apply, minValue, probeResult.deck, probeResult, "entry candidate discovered: proof search");
            }
            if (apply != Reject.NONE) {
                return new Decision(apply, minValue, null, probeResult, apply == Reject.ENTRY_FAILED_CONTEXT ? "entry failed in this context" : apply.name().toLowerCase(Locale.ROOT).replace('_', ' '));
            }
        }
        return new Decision(Reject.NONE, minValue, probeResult.deck, probeResult, "layer " + minValue + ": " + probeResult.formatBuiltFloor());
    }

    private static int getRemainingFloor(FloorBuildPlanner.ProbeResult probeResult) {
        if (probeResult.deck != null && probeResult.deck.getFrontierCount() > 0) {
            return 4;
        }
        if (probeResult.deck != null) {
            return 3;
        }
        if (probeResult.headroomFloorCells > 0) {
            return 2;
        }
        return probeResult.builtFloorCells > 0 ? 1 : 0;
    }

    private MomentsExitedUtils() {
    }

    public static Decision getDataDecision(FloorBuildPlanner.Probe probe, EffectiveLowestData effectiveLowestData, int momentsExitedValue, int j, int remainingLimit, int momentsExitedValue4, Stats stats, boolean momentsExitedFlag, boolean momentsExitedFlag2, boolean momentsExitedFlag3, Predicate<FloorBuildPlanner.Deck> predicate) {
        return MomentsExitedUtils.getDataForProbeEffectiveLowestDataInt(probe, effectiveLowestData, momentsExitedValue, j, remainingLimit, momentsExitedValue4, stats, momentsExitedFlag, momentsExitedFlag2, momentsExitedFlag3, entryFailedx -> predicate.test((FloorBuildPlanner.Deck)entryFailedx) ? Reject.ENTRY_FAILED_CONTEXT : Reject.NONE);
    }

    public static final class Stats {
        public final Map<Reject, Integer> rejectByReason = new LinkedHashMap<Reject, Integer>();
        public int candidates;
        public int activations;
        public int probes;

        public void updateProbesActivations() {
            this.activations = 0;
            this.candidates = 0;
            this.probes = 0;
            this.rejectByReason.clear();
        }

        public void handleProbesActivations(Decision decision) {
            ++this.probes;
            if (decision.isRejectDeck()) {
                ++this.activations;
            } else {
                this.rejectByReason.merge(decision.reject(), 1, Integer::sum);
            }
        }

        public String formatProbesActivations() {
            return "probes=" + this.probes + " candidates=" + this.candidates + " activations=" + this.activations + " rejectByReason=" + String.valueOf(this.rejectByReason);
        }
    }

    public record Decision(Reject reject, int deckY, FloorBuildPlanner.Deck deck, FloorBuildPlanner.ProbeResult probe, String detail) {
        public boolean isRejectDeck() {
            return this.reject == Reject.NONE && this.deck != null;
        }
    }

    public static enum Reject {
        NONE,
        SETTING_DISABLED,
        NO_ELIGIBLE_LAYER,
        NO_BUILT_SEED,
        NO_HEADROOM_NOW,
        NO_CONNECTED_FRONTIER,
        TOO_LITTLE_REMAINING,
        LOW_VALUE,
        NO_ENTRY,
        ALREADY_OWNED_BY_OTHER_MISSION,
        RECENT_EXIT,
        ENTRY_FAILED_CONTEXT,
        NO_ENTRY_CANDIDATES,
        ENTRY_PROOF_SEARCH,
        ENTRY_CAPABILITY_BLOCKED;

    }
}

