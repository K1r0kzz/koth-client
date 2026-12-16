/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public final class InvalidatedRefusals {
    private final Map<Key, Record> refusalMap = new LinkedHashMap<Key, Record>();
    private int invalidatedRefusals;

    public String lookupRefusalReason(long invalidatedRefusalsValue, long invalidatedRefusalsValue2, long invalidatedRefusalsValue3) {
        Key key = new Key(invalidatedRefusalsValue, invalidatedRefusalsValue2);
        Record invalidatedmap = this.refusalMap.get(key);
        if (invalidatedmap == null) {
            return null;
        }
        if (invalidatedmap.dependencyFingerprint() != invalidatedRefusalsValue3) {
            this.refusalMap.remove(key);
            return null;
        }
        ++this.invalidatedRefusals;
        return invalidatedmap.why();
    }

    public void recordRefusal(long invalidatedValue, long invalidatedValue2, long invalidatedValue3, String invalidatedText, int invalidatedValue4) {
        this.refusalMap.put(new Key(invalidatedValue, invalidatedValue2), new Record(invalidatedValue3, invalidatedText != null && !invalidatedText.isBlank() ? invalidatedText : "invalidated", invalidatedValue4));
    }

    public String lookupRefusalReasonForTarget(long invalidatedRefusalsValue, long invalidatedRefusalsValue2) {
        ArrayList<Key> arrayList = new ArrayList<Key>();
        String invalidatedRefusalsText = null;
        for (Map.Entry<Key, Record> entry : this.refusalMap.entrySet()) {
            if (entry.getKey().target() != invalidatedRefusalsValue) continue;
            if (entry.getValue().dependencyFingerprint() != invalidatedRefusalsValue2) {
                arrayList.add(entry.getKey());
                continue;
            }
            if (invalidatedRefusalsText != null) continue;
            invalidatedRefusalsText = entry.getValue().why();
        }
        for (Key key : arrayList) {
            this.refusalMap.remove(key);
        }
        if (invalidatedRefusalsText != null) {
            ++this.invalidatedRefusals;
        }
        return invalidatedRefusalsText;
    }

    public int getInvalidatedRefusals() {
        return this.invalidatedRefusals;
    }

    public String describeStats() {
        return "invalidatedTickets=" + this.refusalMap.size() + " invalidatedRefusals=" + this.invalidatedRefusals;
    }

    public int getTicketCount() {
        return this.refusalMap.size();
    }

    public void clearRefusals() {
        this.refusalMap.clear();
        this.invalidatedRefusals = 0;
    }

    private record Key(long target, long stand) {
    }

    private record Record(long dependencyFingerprint, String why, int tick) {
    }
}

