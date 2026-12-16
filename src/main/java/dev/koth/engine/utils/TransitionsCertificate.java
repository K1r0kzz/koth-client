/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class TransitionsCertificate {
    private String lastTransitionsCertificate = "";
    private int transitionsPassCount;
    private final LinkedHashMap<Long, LinkedHashMap<Long, Certificate>> componentsCertificateMap = new LinkedHashMap<Long, LinkedHashMap<Long, Certificate>>(16, 0.75f, false){

        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, LinkedHashMap<Long, Certificate>> entry) {
            return this.size() > 64;
        }
    };

    public int getCertificateComponents() {
        return this.componentsCertificateMap.size();
    }

    public String getLast() {
        return this.lastTransitionsCertificate;
    }

    public Set<Long> getUnmodifiableSet(long unmodifiableValue) {
        Map componentscertificatemap = this.componentsCertificateMap.get(unmodifiableValue);
        if (componentscertificatemap == null) {
            return Set.of();
        }
        LinkedHashSet<Long> linkedHashSet = new LinkedHashSet<Long>();
        for (Certificate certificate : (Iterable<Certificate>)(Object)(componentscertificatemap.values())) {
            if (certificate.result() != Result.FAIL) continue;
            linkedHashSet.add(certificate.stand());
        }
        return Collections.unmodifiableSet(linkedHashSet);
    }

    private Certificate getRemove(Certificate certificate) {
        LinkedHashMap ifAbsent = this.componentsCertificateMap.computeIfAbsent(certificate.component(), long2 -> new LinkedHashMap<Long, Certificate>(16, 0.75f, false){

            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Certificate> entry) {
                return this.size() > 512;
            }
        });
        Certificate remove = (Certificate)ifAbsent.remove(certificate.stand());
        ifAbsent.put(certificate.stand(), certificate);
        return remove;
    }

    public void updateTransitionsCertificate() {
        this.componentsCertificateMap.clear();
        this.transitionsPassCount = 0;
        this.lastTransitionsCertificate = "";
    }

    public int getPassTransitions(long passTransitionsValue, long l, long l2) {
        Certificate remove = this.getRemove(new Certificate(passTransitionsValue, l, Result.PASS, l2, 0, ""));
        if (remove != null && remove.result() == Result.FAIL) {
            ++this.transitionsPassCount;
            return 1;
        }
        return 0;
    }

    public Result getUnknownRevision(long unknownRevisionValue, long l, long l2) {
        Certificate certificateComponents = this.getCertificateComponents(unknownRevisionValue, l);
        return certificateComponents != null && certificateComponents.geometryRevision() == l2 ? certificateComponents.result() : Result.UNKNOWN;
    }

    public int getRepeats(long repeatsValue, long l, long l2, String repeatsText) {
        String last;
        this.lastTransitionsCertificate = last = repeatsText == null ? "" : repeatsText;
        Certificate certificateComponents = this.getCertificateComponents(repeatsValue, l);
        int repeats = certificateComponents != null && certificateComponents.result() == Result.FAIL ? certificateComponents.repeats() + 1 : 1;
        this.getRemove(new Certificate(repeatsValue, l, Result.FAIL, l2, repeats, last));
        return repeats;
    }

    public Certificate getCertificateComponents(long certificateComponentsValue, long l) {
        Map componentscertificatemap = this.componentsCertificateMap.get(l);
        return componentscertificatemap == null ? null : (Certificate)componentscertificatemap.get(certificateComponentsValue);
    }

    public int getRepeats(long repeatsValue, long l) {
        Certificate certificateComponents = this.getCertificateComponents(repeatsValue, l);
        return certificateComponents == null ? 0 : certificateComponents.repeats();
    }

    public int getCertificateCount() {
        int certificateComponents = 0;
        for (Map map : this.componentsCertificateMap.values()) {
            certificateComponents += map.size();
        }
        return certificateComponents;
    }

    public int getTransitionsPassCount() {
        return this.transitionsPassCount;
    }

    public boolean canFlag(long transitionsCertificateValue, long l) {
        Certificate certificateComponents = this.getCertificateComponents(transitionsCertificateValue, l);
        return certificateComponents != null && certificateComponents.result() == Result.FAIL;
    }

    public String getAppend() {
        int appendCounter = 0;
        int appendCounter2 = 0;
        for (Map map : this.componentsCertificateMap.values()) {
            for (Certificate certificate : (Iterable<Certificate>)(Object)(map.values())) {
                if (certificate.result() == Result.FAIL) {
                    ++appendCounter2;
                    continue;
                }
                ++appendCounter;
            }
        }
        return "RouteCertificate components=" + this.componentsCertificateMap.size() + " pass=" + appendCounter + " fail=" + appendCounter2 + " transitions=" + this.transitionsPassCount + (String)(this.lastTransitionsCertificate.isEmpty() ? "" : " last=" + this.lastTransitionsCertificate);
    }

    public record Certificate(long stand, long component, Result result, long geometryRevision, int repeats, String failureClass) {
    }

    public static enum Result {
        PASS,
        FAIL,
        UNKNOWN;

    }
}

