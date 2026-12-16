/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.HomeReplies;
import dev.koth.engine.utils.RtpClock;
import dev.koth.engine.utils.RtpRegions;
import dev.koth.engine.utils.RtpReplies;
import dev.koth.engine.utils.TpaFlow;
import dev.koth.engine.utils.TpaReplies;
import java.util.List;
import java.util.function.Predicate;

public final class HomeHop {
    private long phaseStartTimeMs;
    public static final String MSG_NO_RTP_COMMAND = "This server has no /rtp - you're still at home.";
    private long menuOpenedAtMs;
    private boolean teleportInProgress;
    public static final String RTP_OPENED_MENU = "/rtp opened a menu it couldn't use - still at home.";
    public static final String MSG_RTP_NO_TELEPORT = "/rtp did not teleport you - you're still at home.";
    public static final String MSG_HOME_NAME_INVALID = "Home Name can only use letters, numbers, - and _.";
    public static final String MSG_NO_FREE_HOME_SLOT = "No free home slot - stopped before /rtp.";
    public static final String MSG_SETHOME_NO_ANSWER = "/sethome did not answer - stopped before /rtp.";
    public static final String MSG_HOME_DID_NOT_RETURN = "/home did not bring you back. Try /home yourself.";
    private final RtpRegions rtpRegions;
    public static final String MSG_REPLACE_HOME_FAILED = "Couldn't replace the old home - stopped before /rtp.";
    private long lastCommandAtMs;
    private final RtpClock rtpClock = new RtpClock();
    private TpaFlow.Spot landingSpot;
    private final String homeName;
    private int goHomeAttempts;
    public static final String SETHOME_OPENED_MENU = "/sethome opened a menu - stopped before /rtp.";
    private long phaseDeadlineMs;
    private TpaFlow.Spot lastSeenSpot;
    private long startedAtMs;
    public static final String MSG_BACK_HOME = "Back home.";
    private String east = "";
    public static final String MSG_HOME_CANCELLED = "/home got cancelled - hold still and try /home.";
    private final String requestedRegion;
    private long teleportExpectedUntilMs;
    public static final String MSG_RTP_REFUSED_IN_COMBAT = "In combat - /rtp refused, you're still at home.";
    public static final String HOME_OPENED_MENU = "/home opened a menu. Use /home to go back yourself.";
    private long finishedAtMs;
    private long nextActionAtMs;
    private TpaFlow.Spot homeSpot;
    public static final String MSG_NO_HOME_COMMAND = "This server has no /home.";
    private long landingSettledSinceMs;
    public static final String MSG_RTP_CANCELLED = "/rtp cancelled - hold still during the countdown.";
    private boolean triedDeleteHome;
    private int chatLimitRetries;
    public static final String MSG_NO_SETHOME_COMMAND = "This server has no /sethome.";
    private long rtpArrivedAtMs;
    private Phase phase = Phase.SET_HOME;
    public static final String MSG_CANNOT_SET_HOME = "Can't set a home here - stopped before /rtp.";
    public static final String MSG_PLAYER_DIED = "You died - Silent Home stopped.";
    private boolean regionPicked;
    public static final String MSG_TIMED_OUT = "Took too long and stopped - use /home to go back.";

    private boolean isNearHomeSpot(TpaFlow.Spot spot) {
        return this.homeSpot != null && spot != null && this.homeSpot.canDim(spot) && this.homeSpot.getAmount(spot) <= 6.0;
    }

    private Action advanceSetHomeWait(Input input, long rtpStoppedTime) {
        if (input.menu()) {
            return this.failMenu(SETHOME_OPENED_MENU, rtpStoppedTime);
        }
        if (rtpStoppedTime < this.phaseDeadlineMs) {
            return Action.INSTANCE;
        }
        if (this.phase == Phase.WAIT_CLEAR) {
            this.phase = Phase.SET_HOME;
            this.nextActionAtMs = rtpStoppedTime;
            return Action.INSTANCE;
        }
        return this.failWith(MSG_SETHOME_NO_ANSWER, rtpStoppedTime);
    }

    private Action parseGoHomeReply(String homeTryText, long homeTryValue) {
        boolean homeTryFlag;
        TpaReplies.Reply textsRequest = TpaReplies.classifyReply(homeTryText);
        boolean bl = homeTryFlag = homeTryValue - this.phaseStartTimeMs <= 5000L;
        if (textsRequest == TpaReplies.Reply.COOLDOWN && TpaReplies.isTeleportWarmupMessage(homeTryText)) {
            textsRequest = TpaReplies.Reply.TELEPORTING;
        }
        switch (textsRequest) {
            case HOME_MISSING: {
                if (!homeTryFlag) break;
                return this.failWith(HomeHop.formatHomeMissingMessage(this.homeName), homeTryValue);
            }
            case UNKNOWN_COMMAND: {
                if (!homeTryFlag || !TpaReplies.canTeleportCommand(homeTryText)) break;
                return this.failWith(MSG_NO_HOME_COMMAND, homeTryValue);
            }
            case TELEPORTING: {
                long compile = TpaReplies.parseCooldownMs(homeTryText);
                this.teleportInProgress = true;
                this.phaseDeadlineMs = Math.max(this.phaseDeadlineMs, homeTryValue + (compile > 0L ? compile : 5000L) + 5000L);
                break;
            }
            case CANCELLED: {
                if (!TpaReplies.isCancelledWarmupMessage(homeTryText)) break;
                return this.scheduleGoHome(homeTryValue, 0L, MSG_HOME_CANCELLED);
            }
            case COOLDOWN: 
            case CANNOT: {
                long homeTryLimit;
                if (!homeTryFlag || !TpaReplies.canTeleportCommand(homeTryText)) break;
                long l = homeTryLimit = textsRequest == TpaReplies.Reply.COOLDOWN ? TpaReplies.parseCooldownMs(homeTryText) : -1L;
                if (homeTryLimit > 30000L) {
                    return this.failWith(HomeHop.formatHomeCooldownMessage(homeTryLimit), homeTryValue);
                }
                return this.scheduleGoHome(homeTryValue, homeTryLimit > 0L ? homeTryLimit + 1000L : 5000L, textsRequest == TpaReplies.Reply.COOLDOWN ? HomeHop.formatHomeCooldownMessage(homeTryLimit) : MSG_HOME_DID_NOT_RETURN);
            }
        }
        return null;
    }

    public static String formatHomeCooldownMessage(long homeHopLimit) {
        return "/home is on cooldown" + (String)(homeHopLimit > 0L ? " for " + TpaFlow.formatText(homeHopLimit) : "") + " - use /home later.";
    }

    private Action sendSetHome(Input input, long lettersNumbersValue) {
        if (!HomeHop.isValidHomeName(this.homeName)) {
            return this.failWith(MSG_HOME_NAME_INVALID, lettersNumbersValue);
        }
        if (!this.isCommandReady(lettersNumbersValue)) {
            return Action.INSTANCE;
        }
        this.homeSpot = input.at();
        this.enterPhase(Phase.WAIT_SET, lettersNumbersValue, 5000L);
        return this.sendCommand("sethome " + this.homeName, lettersNumbersValue);
    }

    private Action sendRtp(long eastRtpValue) {
        if (!this.isCommandReady(eastRtpValue)) {
            return Action.INSTANCE;
        }
        String formatModFloor = this.rtpRegions.pickRegion(this.requestedRegion);
        this.east = RtpRegions.isKnownRegion(formatModFloor) ? formatModFloor : "east";
        this.rtpClock.onRequestSent(eastRtpValue);
        this.teleportInProgress = false;
        this.regionPicked = false;
        this.menuOpenedAtMs = 0L;
        this.enterPhase(Phase.WAIT_RTP, eastRtpValue, 60000L);
        return this.sendCommand("rtp " + this.east, eastRtpValue);
    }

    private Action retryPhaseOrFail(Phase phase, long rtpPhaseValue, String rtpPhaseText) {
        if (this.chatLimitRetries >= 2) {
            return this.failWith(rtpPhaseText, rtpPhaseValue);
        }
        ++this.chatLimitRetries;
        this.phase = phase;
        this.nextActionAtMs = rtpPhaseValue + 2500L;
        return Action.INSTANCE;
    }

    private boolean isCommandReady(long rtpLimit) {
        return rtpLimit >= this.nextActionAtMs && (this.lastCommandAtMs == 0L || rtpLimit - this.lastCommandAtMs >= 1500L);
    }

    public static String formatHomeMissingMessage(String homeHopText) {
        return "No home called " + homeHopText + " - the server did not keep it.";
    }

    public static boolean isValidHomeName(String homeHopText) {
        return homeHopText != null && !homeHopText.isBlank() && TpaFlow.canCompile(homeHopText);
    }

    public String getChosenRegion() {
        return this.east;
    }

    private Action finishAtHome(long homeBackTime) {
        this.phase = Phase.DONE;
        this.finishedAtMs = homeBackTime;
        return new Action(Action.Kind.DONE, MSG_BACK_HOME);
    }

    private boolean isWithinReplyWindow(long homeHopValue) {
        return homeHopValue - this.phaseStartTimeMs <= 3000L;
    }

    private Action failWith(String homePhaseText, long homeBackTime) {
        this.phase = Phase.DONE;
        this.finishedAtMs = homeBackTime;
        return new Action(Action.Kind.FAIL, homePhaseText);
    }

    private Action parseChatLines(Input input, long onlinePhaseValue) {
        List<String> lines = input.lines();
        if (lines != null && !lines.isEmpty()) {
            for (String onlinePhaseText : lines) {
                Action onlinePhase;
                if (onlinePhaseText == null || onlinePhaseText.isBlank() || TpaReplies.isPlayerChatMessage(onlinePhaseText, input.online())) continue;
                if ((onlinePhase = (switch (this.phase.ordinal()) {
                    case 1 -> this.parseSetHomeReply(onlinePhaseText, onlinePhaseValue);
                    default -> null;
                    case 3 -> this.parseDelHomeReply(onlinePhaseText, onlinePhaseValue);
                    case 5 -> this.parseRtpReply(onlinePhaseText, onlinePhaseValue, input.online());
                    case 8 -> this.parseGoHomeReply(onlinePhaseText, onlinePhaseValue);
                })) == null) continue;
                return onlinePhase;
            }
            return null;
        }
        return null;
    }

    private Action advanceWaitHome(Input input, long homeYourselfLimit) {
        if (this.isNearHomeSpot(input.at())) {
            return this.finishAtHome(homeYourselfLimit);
        }
        if (input.menu()) {
            return this.failMenu(HOME_OPENED_MENU, homeYourselfLimit);
        }
        return homeYourselfLimit >= this.phaseDeadlineMs ? this.scheduleGoHome(homeYourselfLimit, 0L, MSG_HOME_DID_NOT_RETURN) : Action.INSTANCE;
    }

    public TpaFlow.Spot getHomeSpot() {
        return this.homeSpot;
    }

    public Action advance(Input input) {
        if (this.phase != Phase.DONE && input != null) {
            boolean homeStoppedFlag;
            long homeStoppedTime = input.now();
            if (this.startedAtMs == 0L) {
                this.startedAtMs = homeStoppedTime;
            }
            TpaFlow.Spot spot = input.at();
            boolean bl = homeStoppedFlag = this.lastSeenSpot != null && spot != null && (!this.lastSeenSpot.canDim(spot) || this.lastSeenSpot.getAmount(spot) > 24.0);
            if (spot != null) {
                this.lastSeenSpot = spot;
            }
            if (input.dead()) {
                return this.failWith(MSG_PLAYER_DIED, homeStoppedTime);
            }
            if (homeStoppedTime - this.startedAtMs > 180000L) {
                return this.failWith(MSG_TIMED_OUT, homeStoppedTime);
            }
            if (spot == null) {
                return Action.INSTANCE;
            }
            Action onlinePhase = this.parseChatLines(input, homeStoppedTime);
            if (onlinePhase != null) {
                return onlinePhase;
            }
            return switch (this.phase.ordinal()) {
                default -> throw new MatchException(null, null);
                case 0 -> this.sendSetHome(input, homeStoppedTime);
                case 1, 3 -> this.advanceSetHomeWait(input, homeStoppedTime);
                case 2 -> this.sendDelHome(homeStoppedTime);
                case 4 -> this.sendRtp(homeStoppedTime);
                case 5 -> this.advanceWaitRtp(input, homeStoppedTime, homeStoppedFlag);
                case 6 -> this.advanceLanding(input, homeStoppedTime);
                case 7 -> this.sendHome(homeStoppedTime);
                case 8 -> this.advanceWaitHome(input, homeStoppedTime);
                case 9 -> Action.INSTANCE;
            };
        }
        return Action.INSTANCE;
    }

    private Action failMenu(String homeMenuText, long homeBackTime) {
        this.phase = Phase.DONE;
        this.finishedAtMs = homeBackTime;
        return new Action(Action.Kind.FAIL_MENU, homeMenuText);
    }

    private Action sendCommand(String commandText, long time) {
        this.lastCommandAtMs = time;
        return new Action(Action.Kind.COMMAND, commandText);
    }

    private boolean hasMovedFarFromHome(TpaFlow.Spot spot) {
        return this.homeSpot != null && spot != null && (!this.homeSpot.canDim(spot) || this.homeSpot.getAmount(spot) > 24.0);
    }

    public boolean isActive(long homePhaseValue) {
        return this.phase != Phase.DONE || homePhaseValue - this.finishedAtMs < 2000L;
    }

    private void enterPhase(Phase phase, long time, long phaseValue) {
        this.phase = phase;
        this.phaseStartTimeMs = time;
        this.phaseDeadlineMs = time + phaseValue;
    }

    public Phase getPhase() {
        return this.phase;
    }

    private Action parseDelHomeReply(String homeOldText, long rtpStoppedTime) {
        if (HomeReplies.isHomeDeletedMessage(homeOldText)) {
            this.phase = Phase.SET_HOME;
            this.nextActionAtMs = rtpStoppedTime;
            return null;
        }
        HomeReplies.SetReply textsHome = HomeReplies.classifySetHomeReply(homeOldText);
        if (textsHome == HomeReplies.SetReply.CHAT_LIMIT && this.isWithinReplyWindow(rtpStoppedTime)) {
            return this.retryPhaseOrFail(Phase.CLEAR_HOME, rtpStoppedTime, MSG_REPLACE_HOME_FAILED);
        }
        return textsHome == HomeReplies.SetReply.NO_COMMAND && this.isWithinReplyWindow(rtpStoppedTime) ? this.failWith(MSG_REPLACE_HOME_FAILED, rtpStoppedTime) : null;
    }

    private Action parseSetHomeReply(String rtpStoppedText, long rtpStoppedTime) {
        switch (HomeReplies.classifySetHomeReply(rtpStoppedText)) {
            case OK: {
                this.phase = Phase.RTP;
                this.nextActionAtMs = rtpStoppedTime;
                break;
            }
            case EXISTS: {
                if (this.triedDeleteHome) {
                    return this.failWith(MSG_REPLACE_HOME_FAILED, rtpStoppedTime);
                }
                this.phase = Phase.CLEAR_HOME;
                this.nextActionAtMs = rtpStoppedTime;
                break;
            }
            case LIMIT: {
                return this.failWith(MSG_NO_FREE_HOME_SLOT, rtpStoppedTime);
            }
            case DENIED: {
                return this.failWith(MSG_CANNOT_SET_HOME, rtpStoppedTime);
            }
            case NO_COMMAND: {
                if (!this.isWithinReplyWindow(rtpStoppedTime)) break;
                return this.failWith(MSG_NO_SETHOME_COMMAND, rtpStoppedTime);
            }
            case CHAT_LIMIT: {
                if (!this.isWithinReplyWindow(rtpStoppedTime)) break;
                return this.retryPhaseOrFail(Phase.SET_HOME, rtpStoppedTime, MSG_SETHOME_NO_ANSWER);
            }
        }
        return null;
    }

    public HomeHop(String homeHopText, String eastText, RtpRegions rtpRegions) {
        this.homeName = homeHopText == null ? "" : homeHopText.trim();
        this.requestedRegion = eastText;
        this.rtpRegions = rtpRegions == null ? new RtpRegions() : rtpRegions;
    }

    private Action sendHome(long homeTrimValue) {
        if (!this.isCommandReady(homeTrimValue)) {
            return Action.INSTANCE;
        }
        ++this.goHomeAttempts;
        this.teleportInProgress = false;
        this.enterPhase(Phase.WAIT_HOME, homeTrimValue, 15000L);
        return this.sendCommand("home " + this.homeName, homeTrimValue);
    }

    private Action parseRtpReply(String rtpYouText, long rtpYouValue, Predicate<String> predicate) {
        RtpReplies.Reply textsCombat = RtpReplies.classifyReply(rtpYouText, rtpYouValue - this.phaseStartTimeMs, predicate);
        switch (textsCombat.kind()) {
            case SEARCHING: {
                this.rtpClock.extendRequestDeadline(rtpYouValue);
                break;
            }
            case WARMUP: {
                long rtpYouBound = RtpReplies.parseWaitMs(rtpYouText);
                this.teleportInProgress = true;
                this.teleportExpectedUntilMs = Math.max(this.teleportExpectedUntilMs, rtpYouValue + Math.max(rtpYouBound, 5000L) + 6000L);
                break;
            }
            case SUCCESS: {
                this.teleportInProgress = true;
                this.teleportExpectedUntilMs = Math.max(this.teleportExpectedUntilMs, rtpYouValue + 6000L);
                break;
            }
            case COOLDOWN: {
                this.rtpClock.onCooldownReply(rtpYouValue, textsCombat.waitMs());
                return this.failWith(HomeHop.formatRtpCooldownMessage(textsCombat.waitMs()), rtpYouValue);
            }
            case COMBAT: {
                return this.failWith(MSG_RTP_REFUSED_IN_COMBAT, rtpYouValue);
            }
            case CHAT_LIMIT: {
                if (!this.isWithinReplyWindow(rtpYouValue)) break;
                this.rtpClock.postponeShort(rtpYouValue);
                return this.retryPhaseOrFail(Phase.RTP, rtpYouValue, MSG_RTP_NO_TELEPORT);
            }
            case UNKNOWN_COMMAND: {
                return this.failWith(MSG_NO_RTP_COMMAND, rtpYouValue);
            }
            case CANCELLED: {
                return this.failWith(MSG_RTP_CANCELLED, rtpYouValue);
            }
        }
        return null;
    }

    private Action scheduleGoHome(long rtpHomeValue, long rtpHomeBound, String rtpHomeText) {
        if (this.goHomeAttempts >= 3) {
            return this.failWith(rtpHomeText, rtpHomeValue);
        }
        this.phase = Phase.GO_HOME;
        this.nextActionAtMs = rtpHomeValue + Math.max(1500L, rtpHomeBound);
        return Action.INSTANCE;
    }

    private Action sendDelHome(long trimRtpValue) {
        if (!this.isCommandReady(trimRtpValue)) {
            return Action.INSTANCE;
        }
        this.triedDeleteHome = true;
        this.enterPhase(Phase.WAIT_CLEAR, trimRtpValue, 5000L);
        return this.sendCommand("delhome " + this.homeName, trimRtpValue);
    }

    private Action advanceWaitRtp(Input input, long time, boolean rtpYouFlag) {
        if (rtpYouFlag || this.hasMovedFarFromHome(input.at())) {
            this.rtpClock.onRtpCompleted(time);
            this.rtpRegions.clearRegionCount(this.east);
            this.phase = Phase.LANDING;
            this.rtpArrivedAtMs = time;
            this.landingSpot = null;
            return Action.INSTANCE;
        }
        if (input.menu()) {
            if (this.menuOpenedAtMs == 0L) {
                this.menuOpenedAtMs = time;
            }
            if (!this.regionPicked) {
                this.regionPicked = true;
                return new Action(Action.Kind.PICK_REGION, this.east);
            }
            return time - this.menuOpenedAtMs > 3000L ? this.failMenu(RTP_OPENED_MENU, time) : Action.INSTANCE;
        }
        this.menuOpenedAtMs = 0L;
        if (time >= this.phaseDeadlineMs) {
            return this.failWith(MSG_RTP_NO_TELEPORT, time);
        }
        if (this.teleportInProgress) {
            return time > this.teleportExpectedUntilMs ? this.failWith(MSG_RTP_NO_TELEPORT, time) : Action.INSTANCE;
        }
        return this.rtpClock.hasRequestTimedOut(time) ? this.failWith(MSG_RTP_NO_TELEPORT, time) : Action.INSTANCE;
    }

    public static String formatRtpCooldownMessage(long homeHopLimit) {
        return "/rtp is on cooldown" + (String)(homeHopLimit > 0L ? " for " + TpaFlow.formatText(homeHopLimit) : "") + " - still at home.";
    }

    private Action advanceLanding(Input input, long time) {
        boolean spotFlag;
        TpaFlow.Spot spot = input.at();
        if (this.landingSpot == null || !this.landingSpot.canDim(spot) || this.landingSpot.getAmount(spot) > 0.6) {
            this.landingSpot = spot;
            this.landingSettledSinceMs = time;
        }
        boolean bl = spotFlag = input.ground() && time - this.landingSettledSinceMs >= 1000L && time - this.rtpArrivedAtMs >= 1500L;
        if (spotFlag || time - this.rtpArrivedAtMs >= 10000L) {
            this.phase = Phase.GO_HOME;
            this.goHomeAttempts = 0;
            this.nextActionAtMs = time;
        }
        return Action.INSTANCE;
    }

    public record Input(long now, TpaFlow.Spot at, boolean ground, boolean menu, boolean dead, List<String> lines, Predicate<String> online) {
    }

    public record Action(Kind kind, String text) {
        public static final Action INSTANCE = new Action(Kind.NONE, null);

        public static enum Kind {
            NONE,
            COMMAND,
            PICK_REGION,
            DONE,
            FAIL,
            FAIL_MENU;

        }
    }

    public static enum Phase {
        SET_HOME,
        WAIT_SET,
        CLEAR_HOME,
        WAIT_CLEAR,
        RTP,
        WAIT_RTP,
        LANDING,
        GO_HOME,
        WAIT_HOME,
        DONE;

    }
}

