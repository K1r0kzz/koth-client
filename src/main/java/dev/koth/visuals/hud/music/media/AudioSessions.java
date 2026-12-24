package dev.koth.visuals.hud.music.media;

import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.FloatByReference;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import dev.koth.visuals.annotations.Nullable;

final class AudioSessions {
   private static final Memory CLSID_ENUMERATOR = WinRtInterop.guid("BCDE0395-E52F-467C-8E3D-C4579291692E");
   private static final Memory IID_ENUMERATOR = WinRtInterop.guid("A95664D2-9614-4F35-A746-DE8DB63617E6");
   private static final Memory IID_SESSION_MANAGER = WinRtInterop.guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F");
   private static final Memory IID_SESSION_CONTROL = WinRtInterop.guid("BFB7FF88-7239-4FC9-8FA2-07C950BE9C6D");
   private static final Memory IID_SIMPLE_VOLUME = WinRtInterop.guid("87CE5498-68D6-44E5-9215-6DA47EF883D8");
   private static final Memory IID_METER = WinRtInterop.guid("C02216F6-8C67-4B5B-9D00-D008E73E0064");
   private static final int RENDER = 0;
   private static final int ACTIVE = 1;
   private static final int EXPIRED = 2;
   @Nullable
   private Pointer enumerator;
   private final List<AudioSessions.VolumeControls> sessions = new ArrayList<>();

   boolean open() {
      return this.enumerator != null;
   }

   void start() throws WinRtInterop.HResultException {
      WinRtInterop.initThread();
      this.enumerator = WinRtInterop.createInstance(CLSID_ENUMERATOR, IID_ENUMERATOR);
   }

   void close() {
      this.releaseSessions();
      WinRtInterop.release(this.enumerator);
      this.enumerator = null;
   }

   boolean found() {
      return !this.sessions.isEmpty();
   }

   private void releaseSessions() {
      for (AudioSessions.VolumeControls volumeControls : this.sessions) {
         WinRtInterop.release(volumeControls.meter());
         WinRtInterop.release(volumeControls.volume());
         WinRtInterop.release(volumeControls.control());
      }

      this.sessions.clear();
   }

   void find(Set<String> executables) throws WinRtInterop.HResultException {
      this.releaseSessions();
      Pointer deviceEnumerator = this.enumerator;
      if (deviceEnumerator != null && !executables.isEmpty()) {
         PointerByReference collectionRef = new PointerByReference();
         WinRtInterop.check(WinRtInterop.call(deviceEnumerator, 3, 0, 1, collectionRef), "EnumAudioEndpoints");
         Pointer pointer = collectionRef.getValue();
         if (pointer != null) {
            try {
               int deviceCount = WinRtInterop.getInt(pointer, 3, "Devices.Count");

               for (int i = 0; i < deviceCount; i++) {
                  PointerByReference deviceRef = new PointerByReference();
                  if (WinRtInterop.call(pointer, 4, i, deviceRef) >= 0 && deviceRef.getValue() != null) {
                     try {
                        this.findOn(deviceRef.getValue(), executables);
                     } finally {
                        WinRtInterop.release(deviceRef.getValue());
                     }
                  }
               }
            } finally {
               WinRtInterop.release(pointer);
            }
         }
      }
   }

   private void findOn(Pointer device, Set<String> executables) throws WinRtInterop.HResultException {
      PointerByReference managerRef = new PointerByReference();
      if (WinRtInterop.call(device, 3, IID_SESSION_MANAGER, 23, null, managerRef) >= 0 && managerRef.getValue() != null) {
         Pointer manager = managerRef.getValue();

         try {
            Pointer sessionEnumerator = WinRtInterop.getObject(manager, 5, "GetSessionEnumerator");
            if (sessionEnumerator != null) {
               try {
                  int sessionCount = WinRtInterop.getInt(sessionEnumerator, 3, "Sessions.Count");

                  for (int i = 0; i < sessionCount; i++) {
                     PointerByReference sessionRef = new PointerByReference();
                     if (WinRtInterop.call(sessionEnumerator, 4, i, sessionRef) >= 0 && sessionRef.getValue() != null) {
                        try {
                           this.consider(sessionRef.getValue(), executables);
                        } finally {
                           WinRtInterop.release(sessionRef.getValue());
                        }
                     }
                  }

                  return;
               } finally {
                  WinRtInterop.release(sessionEnumerator);
               }
            }
         } finally {
            WinRtInterop.release(manager);
         }
      }
   }

   private void consider(Pointer pointer, Set<String> executables) throws WinRtInterop.HResultException {
      Pointer control = WinRtInterop.queryInterface(pointer, IID_SESSION_CONTROL);
      boolean retained = false;

      try {
         if (WinRtInterop.getInt(control, 3, "Session.State") == 2 || !executables.contains(executable(control))) {
            return;
         }

         Pointer volume = WinRtInterop.queryInterface(control, IID_SIMPLE_VOLUME);
         Pointer meter = null;

         try {
            meter = WinRtInterop.queryInterface(control, IID_METER);
         } catch (WinRtInterop.HResultException exception) {
         }

         this.sessions.add(new AudioSessions.VolumeControls(control, volume, meter));
         retained = true;
      } finally {
         if (!retained) {
            WinRtInterop.release(control);
         }
      }
   }

   private static String executable(Pointer control) {
      PointerByReference pointerByReference = new PointerByReference();
      if (WinRtInterop.call(control, 12, pointerByReference) >= 0) {
         String lowerCase = WinRtInterop.taskString(pointerByReference.getValue()).toLowerCase(Locale.ROOT);
         int extensionIndex = lowerCase.lastIndexOf(".exe");
         if (extensionIndex > 0) {
            int nameStart = Math.max(lowerCase.lastIndexOf(92, extensionIndex), lowerCase.lastIndexOf(124, extensionIndex)) + 1;
            return lowerCase.substring(nameStart, extensionIndex + 4);
         }
      }

      IntByReference intByReference = new IntByReference();
      return WinRtInterop.call(control, 14, intByReference) >= 0 && intByReference.getValue() != 0
         ? ProcessHandle.of(intByReference.getValue() & 4294967295L)
            .flatMap(processHandle -> processHandle.info().command())
            .map(processHandle -> processHandle.substring(Math.max(processHandle.lastIndexOf(92), processHandle.lastIndexOf(47)) + 1).toLowerCase(Locale.ROOT))
            .orElse("")
         : "";
   }

   boolean alive() throws WinRtInterop.HResultException {
      for (AudioSessions.VolumeControls volumeControls : this.sessions) {
         if (WinRtInterop.getInt(volumeControls.control(), 3, "Session.State") == 2) {
            return false;
         }
      }

      return true;
   }

   float volume() throws WinRtInterop.HResultException {
      if (this.sessions.isEmpty()) {
         return -1.0F;
      } else {
         FloatByReference floatByReference = new FloatByReference();
         WinRtInterop.check(WinRtInterop.call(this.sessions.getFirst().volume(), 4, floatByReference), "GetMasterVolume");
         return floatByReference.getValue();
      }
   }

   boolean muted() throws WinRtInterop.HResultException {
      return this.sessions.isEmpty() ? false : WinRtInterop.getInt(this.sessions.getFirst().volume(), 6, "GetMute") != 0;
   }

   void setVolume(float level) throws WinRtInterop.HResultException {
      float clamped = Math.max(0.0F, Math.min(1.0F, level));

      for (AudioSessions.VolumeControls volumeControls : this.sessions) {
         WinRtInterop.check(WinRtInterop.call(volumeControls.volume(), 3, clamped, null), "SetMasterVolume");
      }
   }

   void setMuted(boolean muted) throws WinRtInterop.HResultException {
      for (AudioSessions.VolumeControls volumeControls : this.sessions) {
         WinRtInterop.check(WinRtInterop.call(volumeControls.volume(), 5, muted ? 1 : 0, null), "SetMute");
      }
   }

   float peak() throws WinRtInterop.HResultException {
      float maxPeak = 0.0F;
      FloatByReference floatByReference = new FloatByReference();

      for (AudioSessions.VolumeControls volumeControls : this.sessions) {
         if (volumeControls.meter() != null && WinRtInterop.call(volumeControls.meter(), 3, floatByReference) >= 0) {
            maxPeak = Math.max(maxPeak, floatByReference.getValue());
         }
      }

      return maxPeak;
   }

   private record VolumeControls(Pointer control, Pointer volume, @Nullable Pointer meter) {
   }
}
