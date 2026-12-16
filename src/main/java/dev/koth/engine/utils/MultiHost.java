/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MultiHost {
    private boolean presentActive;
    private final Map<String, String> presentStringMap;
    private final Set<String> presentStringSet = new LinkedHashSet<String>();

    public boolean isFlag() {
        return this.presentActive;
    }

    public void updateFlag() {
        this.presentStringSet.clear();
        this.presentStringMap.clear();
        this.presentActive = false;
    }

    private String formatText(String multiHostText) {
        String multiHostText2 = this.presentStringMap.get(multiHostText);
        return multiHostText2 != null && !multiHostText2.isBlank() ? multiHostText2 : multiHostText.substring(0, Math.min(6, multiHostText.length()));
    }

    public Result getInstancePresent(List<Member> list, String presentText) {
        LinkedHashSet<String> linkedHashSet = new LinkedHashSet<String>();
        if (list != null) {
            for (Member member : list) {
                if (member == null || member.id() == null || member.id().isEmpty() || presentText != null && presentText.equals(member.id())) continue;
                if (member.name() != null && !member.name().isBlank()) {
                    this.presentStringMap.put(member.id(), member.name());
                }
                if (!member.present()) continue;
                linkedHashSet.add(member.id());
            }
        }
        if (!this.presentActive) {
            this.presentActive = true;
            this.presentStringSet.clear();
            this.presentStringSet.addAll(linkedHashSet);
            return Result.INSTANCE;
        }
        ArrayList<String> arrayList = new ArrayList<String>();
        for (String multiHostText : linkedHashSet) {
            if (this.presentStringSet.contains(multiHostText)) continue;
            arrayList.add(this.formatText(multiHostText));
        }
        ArrayList<String> arrayList2 = new ArrayList<String>();
        for (String tickx : this.presentStringSet) {
            if (linkedHashSet.contains(tickx)) continue;
            arrayList2.add(this.formatText(tickx));
        }
        this.presentStringSet.clear();
        this.presentStringSet.addAll(linkedHashSet);
        return arrayList.isEmpty() && arrayList2.isEmpty() ? Result.INSTANCE : new Result(arrayList, arrayList2);
    }

    public MultiHost() {
        this.presentStringMap = new LinkedHashMap<String, String>();
    }

    public record Member(String id, String name, boolean present) {
    }

    public record Result(List<String> arrived, List<String> departed) {
        public static final Result INSTANCE = new Result(List.of(), List.of());

        public boolean isDepartedArrived() {
            return !this.arrived.isEmpty() || !this.departed.isEmpty();
        }
    }
}

