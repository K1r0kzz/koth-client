/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.koth.engine.utils.DocJsonApi;
import dev.koth.engine.utils.PayloadJson;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class JsonDoc {
    private JsonObject jsonObject;
    private volatile long versionTime;
    private long maxSequenceNumber;
    private volatile State enteringConnectedType = State.IDLE;
    private volatile long versionNetTime = -1L;
    private volatile String offlineText;
    private volatile String versionText;
    private volatile long docTimestamp;
    private volatile Thread thread;
    private volatile boolean equals;
    private volatile long jsonValue;
    private final ConcurrentLinkedQueue<PayloadJson> concurrentLinkedQueue;
    private volatile String offlineTextNetVersion;
    private volatile JsonObject jsonObjectJson = new JsonObject();
    private JsonArray jsonArray;
    private volatile String offlineText4NetVersion;
    private volatile JsonObject jsonObjectNetVersion;
    private long versionJsonValue;
    private final Object versionObject = new Object();
    private volatile String unexpected = "";
    private final DocJsonApi versionJsonDocJsonApi;
    private long docJsonValue = -1L;
    private volatile boolean versionFlag;
    private volatile String leaveKothText;
    private volatile int versionNetValue;
    private volatile String leaveOfflineText;
    private long longValue = -1L;
    private volatile boolean netKothFlag;
    private volatile String offlineText2NetVersion;
    private final ConcurrentLinkedQueue<PayloadJson> doc;
    private volatile String versionJsonText;

    public long getVersionNetTime() {
        return Math.max(0L, this.versionNetTime);
    }

    public boolean isVersionFlag() {
        return this.versionFlag;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void updateVersionJson() {
        PayloadJson payloadJson;
        ArrayList<PayloadJson> arrayList = new ArrayList<PayloadJson>();
        while (arrayList.size() < 64 && (payloadJson = this.concurrentLinkedQueue.poll()) != null) {
            arrayList.add(payloadJson);
        }
        JsonArray jsonArray = new JsonArray();
        for (PayloadJson payloadJson2 : arrayList) {
            jsonArray.add((JsonElement)payloadJson2.getSeqProperty());
        }
        boolean versionJsonFlag = this.leaveKothText != null && this.leaveKothText.equals(this.versionJsonText);
        JsonObject jsonObject = versionJsonFlag ? this.jsonObjectNetVersion : null;
        DocJsonApi.Result<DocJsonApi.Snapshot> retainedMessages = this.versionJsonDocJsonApi.getRetainedMessages(this.leaveOfflineText, this.leaveKothText, this.jsonObjectJson, jsonArray, this.maxSequenceNumber, jsonObject, this.jsonValue, this.docTimestamp);
        if (!retainedMessages.offlineFlag) {
            for (PayloadJson concurrentQueueText : arrayList) {
                this.concurrentLinkedQueue.offer(concurrentQueueText);
            }
            if (!"NOT_FOUND".equals(retainedMessages.closedOfflineText) && !"CLOSED".equals(retainedMessages.closedOfflineText)) {
                this.equals = true;
                this.unexpected = retainedMessages.closedOfflineText;
            } else {
                this.enteringConnectedType = State.CLOSED;
            }
        } else {
            this.equals = false;
            this.unexpected = "";
            DocJsonApi.Snapshot offlineObject = (DocJsonApi.Snapshot)retainedMessages.offlineObject;
            if (offlineObject.versionJsonActive) {
                this.enteringConnectedType = State.CLOSED;
            } else {
                this.versionJsonText = offlineObject.versionJsonText != null ? offlineObject.versionJsonText : this.versionJsonText;
                this.versionText = offlineObject.versionText != null ? offlineObject.versionText : this.versionText;
                this.versionTime = offlineObject.versionTime;
                boolean versionFlag = this.versionFlag;
                if (versionFlag) {
                    long versionNetTime;
                    this.versionFlag = false;
                    this.versionNetTime = versionNetTime = offlineObject.jsonObject != null && offlineObject.jsonObject.has("version") ? offlineObject.jsonObject.get("version").getAsLong() : 0L;
                    int versionNetValue = 0;
                    if (offlineObject.jsonArray2VersionJson != null) {
                        for (JsonElement jsonElement : offlineObject.jsonArray2VersionJson) {
                            if (!jsonElement.isJsonObject()) continue;
                            ++versionNetValue;
                        }
                    }
                    this.versionNetValue = versionNetValue;
                }
                Object versionNetTime = this.versionObject;
                synchronized (versionNetTime) {
                    long longValue;
                    if (offlineObject.jsonArray != null) {
                        this.jsonArray = offlineObject.jsonArray;
                    }
                    if (offlineObject.jsonObject != null && offlineObject.jsonObject.has("version") && (longValue = offlineObject.jsonObject.get("version").getAsLong()) > this.longValue && longValue > this.versionNetTime) {
                        this.jsonObject = offlineObject.jsonObject;
                        this.longValue = longValue;
                    }
                    this.versionJsonValue = Math.max(this.versionJsonValue, offlineObject.snapshotTime);
                }
                if (versionFlag) {
                    this.maxSequenceNumber = Math.max(this.maxSequenceNumber, offlineObject.snapshotTime);
                } else if (offlineObject.jsonArray2VersionJson != null) {
                    long versionJsonBound = this.maxSequenceNumber;
                    for (JsonElement jsonElement2 : offlineObject.jsonArray2VersionJson) {
                        PayloadJson payloadSeq;
                        if (!jsonElement2.isJsonObject() || (payloadSeq = PayloadJson.getPayloadSeq(jsonElement2.getAsJsonObject())) == null || payloadSeq.seq >= 0L && payloadSeq.seq <= this.maxSequenceNumber) continue;
                        if (this.leaveKothText != null && this.leaveKothText.equals(payloadSeq.from)) {
                            versionJsonBound = Math.max(versionJsonBound, payloadSeq.seq);
                            continue;
                        }
                        this.doc.offer(payloadSeq);
                        if (payloadSeq.seq <= versionJsonBound) continue;
                        versionJsonBound = payloadSeq.seq;
                    }
                    this.maxSequenceNumber = Math.max(this.maxSequenceNumber, Math.max(versionJsonBound, offlineObject.snapshotTime));
                }
            }
        }
    }

    public void handleConcurrentQueue(PayloadJson payloadJson) {
        if (payloadJson != null) {
            this.concurrentLinkedQueue.offer(payloadJson);
        }
    }

    public JsonDoc(DocJsonApi api) {
        this.jsonArray = new JsonArray();
        this.doc = new ConcurrentLinkedQueue();
        this.concurrentLinkedQueue = new ConcurrentLinkedQueue();
        this.versionJsonDocJsonApi = api;
    }

    public void updateLeaveKoth() {
        this.netKothFlag = false;
        Thread thread = this.thread;
        if (thread != null) {
            thread.interrupt();
        }
        this.thread = null;
        String leaveOfflineText = this.leaveOfflineText;
        String leaveKothText = this.leaveKothText;
        if (leaveOfflineText != null && leaveKothText != null) {
            Thread thread2 = new Thread(() -> {
                try {
                    this.versionJsonDocJsonApi.handleMemberPost(leaveOfflineText, leaveKothText);
                } catch (Exception exception) {
                    // empty catch block
                }
            }, "koth-build-leave");
            thread2.setDaemon(true);
            thread2.start();
        }
        this.enteringConnectedType = State.IDLE;
    }

    public String getVersionJsonText() {
        return this.versionJsonText;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void handleDocJson(Consumer consumer) {
        PayloadJson payloadJson;
        JsonArray jsonArray;
        JsonObject jsonObject = null;
        long docJsonValue = -1L;
        Object object = this.versionObject;
        synchronized (object) {
            jsonArray = this.jsonArray;
            if (this.jsonObject != null && this.longValue > this.docJsonValue) {
                jsonObject = this.jsonObject;
                docJsonValue = this.longValue;
                this.docJsonValue = this.longValue;
                this.docTimestamp = this.longValue;
            }
        }
        if (jsonArray != null) {
            consumer.handleHostMulti(jsonArray, this.versionJsonText, this.versionTime);
        }
        if (jsonObject != null && jsonObject.has("doc") && jsonObject.get("doc").isJsonObject()) {
            consumer.handleHostMulti(docJsonValue, jsonObject.getAsJsonObject("doc"));
        }
        while ((payloadJson = this.doc.poll()) != null) {
            consumer.handleHostMulti(payloadJson);
        }
    }

    public void handleJsonTime(JsonObject jsonObject, long time) {
        this.jsonObjectNetVersion = jsonObject;
        this.jsonValue = time;
    }

    public State getEnteringConnectedType() {
        return this.enteringConnectedType;
    }

    private void updateUnexpectedEntering() {
        while (this.netKothFlag) {
            try {
                switch (this.enteringConnectedType.ordinal()) {
                    case 1: {
                        this.updateOfflineText();
                        break;
                    }
                    case 2: {
                        this.updateVersionJson();
                        break;
                    }
                    default: {
                        return;
                    }
                }
            } catch (Exception e) {
                this.unexpected = "unexpected";
            }
            try {
                Thread.sleep(this.equals ? 3000L : 900L);
            } catch (InterruptedException e2) {
                return;
            }
        }
    }

    public String getVersionText() {
        return this.versionText;
    }

    private void updateOfflineText() {
        DocJsonApi.Result<DocJsonApi.Membership> propertyMismatch = this.versionJsonDocJsonApi.getPropertyMismatch(this.offlineTextNetVersion, this.offlineText2NetVersion, this.offlineText, this.offlineText4NetVersion);
        if (!propertyMismatch.offlineFlag) {
            this.equals = "OFFLINE".equals(propertyMismatch.closedOfflineText);
            this.unexpected = propertyMismatch.closedOfflineText;
            if (!this.equals) {
                this.enteringConnectedType = State.ERROR;
            }
        } else {
            DocJsonApi.Membership offlineObject = (DocJsonApi.Membership)propertyMismatch.offlineObject;
            this.leaveOfflineText = offlineObject.offlineText;
            this.leaveKothText = offlineObject.membershipText;
            this.versionJsonText = offlineObject.offlineVersionJsonText;
            this.versionText = offlineObject.offlineVersionText;
            this.equals = false;
            this.unexpected = "";
            this.enteringConnectedType = State.CONNECTED;
        }
    }

    public String getLeaveKothText() {
        return this.leaveKothText;
    }

    public String getUnexpected() {
        return this.unexpected;
    }

    public void handleJson(JsonObject jsonObject) {
        if (jsonObject != null) {
            this.jsonObjectJson = jsonObject;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public void handleNetVersion(String offlineText, String offlineText2, String offlineText3, String offlineText4) {
        this.updateLeaveKoth();
        this.offlineTextNetVersion = offlineText;
        this.offlineText2NetVersion = offlineText2;
        this.offlineText = offlineText3;
        this.offlineText4NetVersion = offlineText4;
        this.leaveOfflineText = null;
        this.leaveKothText = null;
        this.versionJsonText = null;
        this.versionText = null;
        this.unexpected = "";
        this.equals = false;
        this.jsonObjectNetVersion = null;
        this.jsonValue = 0L;
        this.docTimestamp = 0L;
        Object object = this.versionObject;
        synchronized (object) {
            this.jsonArray = new JsonArray();
            this.jsonObject = null;
            this.longValue = -1L;
            this.docJsonValue = -1L;
            this.maxSequenceNumber = 0L;
            this.versionJsonValue = 0L;
            this.versionFlag = true;
            this.versionNetValue = 0;
            this.versionNetTime = -1L;
            this.doc.clear();
            this.concurrentLinkedQueue.clear();
        }
        this.enteringConnectedType = State.ENTERING;
        this.netKothFlag = true;
        Thread thread = new Thread(this::updateUnexpectedEntering, "koth-build-net");
        thread.setDaemon(true);
        this.thread = thread;
        thread.start();
    }

    public int getVersionNetValue() {
        return this.versionNetValue;
    }

    public boolean isEquals() {
        return this.equals;
    }

    public static enum State {
        IDLE,
        ENTERING,
        CONNECTED,
        CLOSED,
        ERROR;

    }

    public static interface Consumer {
        public void handleHostMulti(JsonArray var1, String var2, long var3);

        public void handleHostMulti(PayloadJson var1);

        public void handleHostMulti(long var1, JsonObject var3);
    }
}

