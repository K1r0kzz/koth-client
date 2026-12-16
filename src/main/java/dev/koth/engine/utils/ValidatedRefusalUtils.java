/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.LocalUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public final class ValidatedRefusalUtils {
    public static Result getPhantomDecisionData(int phantomDecisionValue, int localValue, int phantomDecisionValue3, boolean phantomDecisionFlag, int betterAlternativeLimit, List<AlternativeTicket> list, Validator validator) {
        return ValidatedRefusalUtils.getAlternativeValidated(phantomDecisionValue, localValue, phantomDecisionValue3, phantomDecisionFlag, betterAlternativeLimit, list, validator, true);
    }

    public static Result getAlternativeValidated(int alternativeValidatedValue, int localValue, int alternativeValidatedValue3, boolean alternativeValidatedFlag, int betterAlternativeLimit, List<AlternativeTicket> list, Validator validator, boolean alternativeValidatedFlag2) {
        ArrayList<AlternativeTicket> arrayList = new ArrayList<AlternativeTicket>(list == null ? List.of() : list);
        ArrayList<Phantom> arrayList2 = new ArrayList<Phantom>();
        while (true) {
            String alternativeValidatedText;
            ArrayList<LocalUtils.Alternative> arrayList3 = new ArrayList<LocalUtils.Alternative>(arrayList.size());
            for (AlternativeTicket alternativeTicket : arrayList) {
                arrayList3.add(alternativeTicket.getAssetRegion());
            }
            LocalUtils.Decision betterAlternative = LocalUtils.getBetterAlternative(alternativeValidatedValue, localValue, alternativeValidatedValue3, alternativeValidatedFlag, betterAlternativeLimit, arrayList3, 0L, null, alternativeValidatedFlag2);
            if (betterAlternative.go()) {
                return new Result(arrayList2.isEmpty() ? Decision.ACCEPT_CURRENT : Decision.NO_VALID_ALTERNATIVE, betterAlternative, null, arrayList2, (String)(arrayList2.isEmpty() ? betterAlternative.reason().name() : betterAlternative.reason().name() + " after " + arrayList2.size() + " phantom alternative(s)"));
            }
            AlternativeTicket surroundKitType = null;
            for (AlternativeTicket alternativeTicket3 : arrayList) {
                if (betterAlternative.best() == null || alternativeTicket3.target() != betterAlternative.best().representative() || !alternativeTicket3.kind().equals(betterAlternative.best().kind())) continue;
                surroundKitType = alternativeTicket3;
                break;
            }
            if (surroundKitType == null) {
                return new Result(Decision.NO_VALID_ALTERNATIVE, betterAlternative, null, arrayList2, "refusal named no ticket");
            }
            String string = alternativeValidatedText = validator == null ? null : (String)validator.apply(surroundKitType);
            if (alternativeValidatedText == null) {
                return new Result(Decision.REDIRECT_TO_ALTERNATIVE, betterAlternative, surroundKitType, arrayList2, "BETTER_ALTERNATIVE validated");
            }
            arrayList2.add(new Phantom(surroundKitType, alternativeValidatedText));
            int indexOf = arrayList.indexOf(surroundKitType);
            arrayList.remove(indexOf);
            if (surroundKitType.members().isEmpty()) continue;
            arrayList.add(indexOf, surroundKitType.getMemberLayers());
        }
    }

    private ValidatedRefusalUtils() {
    }

    public static interface Validator
    extends Function<AlternativeTicket, String> {
    }

    public record Result(Decision decision, LocalUtils.Decision roi, AlternativeTicket alternative, List<Phantom> phantoms, String reason) {
        public String getAppend() {
            return "decision=" + String.valueOf((Object)this.decision) + " roi=" + (this.roi == null ? "none" : this.roi.getAppend()) + " phantomRejected=" + this.phantoms.size() + (String)(this.alternative == null ? "" : " alternative=" + this.alternative.getFormat()) + " reason=" + this.reason;
        }

        public boolean isDecisionRedirect() {
            return this.decision == Decision.REDIRECT_TO_ALTERNATIVE;
        }

        public int getPhantoms() {
            return this.phantoms.size();
        }
    }

    public record AlternativeTicket(String kind, long target, long stand, int layer, int expected, double cost, long region, long missionId, long assetId, String owner, long proofRevision, List<Long> members, List<Long> memberStands, List<Integer> memberLayers) {
        public AlternativeTicket(String cost, long target, long stand, int layer, int expected, double kind) {
            this(cost, target, stand, layer, expected, kind, 0L, 0L, 0L, "UNASSIGNED", 0L, List.of());
        }

        public AlternativeTicket(String cost, long missionId, long layer, int target, int stand, double kind, long region, long members, long owner, String expected, long assetId, List<Long> proofRevision) {
            this(cost, missionId, layer, target, stand, kind, region, members, owner, expected, assetId, proofRevision, List.of(), List.of());
        }

        public AlternativeTicket {
            kind = kind == null ? "LOCAL" : kind;
            owner = owner == null ? "UNASSIGNED" : owner;
            expected = Math.max(0, expected);
            members = members == null ? List.of() : List.copyOf(members);
            memberStands = memberStands != null && memberStands.size() == members.size() ? List.copyOf(memberStands) : List.of();
            memberLayers = memberLayers != null && memberLayers.size() == members.size() ? List.copyOf(memberLayers) : List.of();
        }

        public LocalUtils.Alternative getAssetRegion() {
            return new LocalUtils.Alternative(this.kind, this.expected, this.cost, this.target, this.owner, this.missionId, this.assetId, this.region);
        }

        public String getFormat() {
            return String.format(Locale.ROOT, "%s(target=%d stand=%d layer=%d expected=%d cost=%.0f roi=%.3f mission=%d asset=%d region=%d members=%d)", this.kind, this.target, this.stand, this.layer, this.expected, this.cost, this.getExpectedCost(), this.missionId, this.assetId, this.region, this.members.size());
        }

        public AlternativeTicket getMemberLayers() {
            if (this.members.isEmpty()) {
                return this;
            }
            long memberLayersValue = this.memberStands.isEmpty() ? this.stand : this.memberStands.get(0);
            int memberLayersValue2 = this.memberLayers.isEmpty() ? this.layer : this.memberLayers.get(0);
            return new AlternativeTicket(this.kind, this.members.get(0), memberLayersValue, memberLayersValue2, this.expected - 1, this.cost, this.region, this.missionId, this.assetId, this.owner, this.proofRevision, this.members.subList(1, this.members.size()), this.memberStands.isEmpty() ? List.of() : this.memberStands.subList(1, this.memberStands.size()), this.memberLayers.isEmpty() ? List.of() : this.memberLayers.subList(1, this.memberLayers.size()));
        }

        public double getExpectedCost() {
            return this.expected <= 0 ? 0.0 : (double)this.expected / (1.0 + Math.max(0.0, this.cost));
        }
    }

    public static enum Decision {
        ACCEPT_CURRENT,
        REDIRECT_TO_ALTERNATIVE,
        NO_VALID_ALTERNATIVE;

    }

    public record Phantom(AlternativeTicket ticket, String why) {
        public String formatTicketWhy() {
            return this.ticket.kind() + "@" + this.ticket.target() + ": " + this.why;
        }
    }
}

