package dev.koth.visuals.hud.music.media;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.ByteByReference;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import java.util.Locale;
import dev.koth.visuals.annotations.Nullable;

final class WinRtInterop {
   static final int S_OK = 0;
   static final int S_FALSE = 1;
   private static final int CHANGED_MODE = -2147417850;
   static final Memory IID_ASYNC_INFO = guid("00000036-0000-0000-C000-000000000046");
   static final Memory IID_STREAM = guid("0000000C-0000-0000-C000-000000000046");
   private static final NativeLibrary COMBASE = NativeLibrary.getInstance("combase");
   private static final NativeLibrary OLE32 = NativeLibrary.getInstance("ole32");
   private static final NativeLibrary KERNEL32 = NativeLibrary.getInstance("kernel32");
   private static final NativeLibrary SHCORE = NativeLibrary.getInstance("shcore");
   private static final Function RO_INITIALIZE = COMBASE.getFunction("RoInitialize", 63);
   private static final Function RO_GET_ACTIVATION_FACTORY = COMBASE.getFunction("RoGetActivationFactory", 63);
   private static final Function CREATE_STRING = COMBASE.getFunction("WindowsCreateString", 63);
   private static final Function DELETE_STRING = COMBASE.getFunction("WindowsDeleteString", 63);
   private static final Function STRING_BUFFER = COMBASE.getFunction("WindowsGetStringRawBuffer", 63);
   private static final Function CO_CREATE_INSTANCE = OLE32.getFunction("CoCreateInstance", 63);
   private static final Function CO_TASK_MEM_FREE = OLE32.getFunction("CoTaskMemFree", 63);
   private static final Function PRECISE_TIME = KERNEL32.getFunction("GetSystemTimePreciseAsFileTime", 63);
   private static final Function STREAM_OVER_RANDOM_ACCESS = SHCORE.getFunction("CreateStreamOverRandomAccessStream", 63);

   private WinRtInterop() {
   }

   static void initThread() throws WinRtInterop.HResultException {
      int hr = RO_INITIALIZE.invokeInt(new Object[]{1});
      if (hr < 0 && hr != -2147417850) {
         throw new WinRtInterop.HResultException("RoInitialize", hr);
      }
   }

   static Pointer activationFactory(String text, Memory memory) throws WinRtInterop.HResultException {
      Pointer hString = hstring(text);

      Pointer factory;
      try {
         PointerByReference pointerByReference = new PointerByReference();
         check(RO_GET_ACTIVATION_FACTORY.invokeInt(new Object[]{hString, memory, pointerByReference}), "RoGetActivationFactory " + text);
         factory = nonNull(pointerByReference.getValue(), "RoGetActivationFactory " + text);
      } finally {
         deleteString(hString);
      }

      return factory;
   }

   static Pointer createInstance(Memory clsid, Memory iid) throws WinRtInterop.HResultException {
      PointerByReference pointerByReference = new PointerByReference();
      check(CO_CREATE_INSTANCE.invokeInt(new Object[]{clsid, null, 23, iid, pointerByReference}), "CoCreateInstance");
      return nonNull(pointerByReference.getValue(), "CoCreateInstance");
   }

   static int call(Pointer pointer, int index, Object... callItems) {
      Pointer entries = pointer.getPointer(0L).getPointer((long)index * Native.POINTER_SIZE);
      Object[] items = new Object[callItems.length + 1];
      items[0] = pointer;
      System.arraycopy(callItems, 0, items, 1, callItems.length);
      return Function.getFunction(entries, 63).invokeInt(items);
   }

   static void check(int hr, String text) throws WinRtInterop.HResultException {
      if (hr < 0) {
         throw new WinRtInterop.HResultException(text, hr);
      }
   }

   private static Pointer nonNull(@Nullable Pointer pointer, String text) throws WinRtInterop.HResultException {
      if (pointer == null) {
         throw new WinRtInterop.HResultException(text + " returned null", -2147467261);
      } else {
         return pointer;
      }
   }

   static void release(@Nullable Pointer pointer) {
      if (pointer != null) {
         call(pointer, 2);
      }
   }

   static Pointer queryInterface(Pointer control, Memory memory) throws WinRtInterop.HResultException {
      PointerByReference pointerByReference = new PointerByReference();
      check(call(control, 0, memory, pointerByReference), "QueryInterface");
      return nonNull(pointerByReference.getValue(), "QueryInterface");
   }

   @Nullable
   static Pointer getObject(Pointer pointer, int index, String text) throws WinRtInterop.HResultException {
      PointerByReference pointerByReference = new PointerByReference();
      check(call(pointer, index, pointerByReference), text);
      return pointerByReference.getValue();
   }

   static Pointer getRequired(Pointer manager, int index, String text) throws WinRtInterop.HResultException {
      return nonNull(getObject(manager, index, text), text);
   }

   static int getInt(Pointer pointer, int index, String text) throws WinRtInterop.HResultException {
      IntByReference intByReference = new IntByReference();
      check(call(pointer, index, intByReference), text);
      return intByReference.getValue();
   }

   static long getLong(Pointer timeline, int index, String text) throws WinRtInterop.HResultException {
      LongByReference longByReference = new LongByReference();
      check(call(timeline, index, longByReference), text);
      return longByReference.getValue();
   }

   static boolean getBoolean(Pointer controls, int index, String text) throws WinRtInterop.HResultException {
      ByteByReference byteByReference = new ByteByReference();
      check(call(controls, index, byteByReference), text);
      return byteByReference.getValue() != 0;
   }

   static String getString(Pointer pointer, int index, String stringText) throws WinRtInterop.HResultException {
      PointerByReference pointerByReference = new PointerByReference();
      check(call(pointer, index, pointerByReference), stringText);
      Pointer hString = pointerByReference.getValue();

      String text;
      try {
         text = string(hString);
      } finally {
         deleteString(hString);
      }

      return text;
   }

   static int getReferenceInt(Pointer playbackInfo, int index, String text, int fallback) throws WinRtInterop.HResultException {
      Pointer reference = getObject(playbackInfo, index, text);
      if (reference == null) {
         return fallback;
      } else {
         int referenceInt;
         try {
            referenceInt = getInt(reference, 6, text + ".Value");
         } finally {
            release(reference);
         }

         return referenceInt;
      }
   }

   static int getReferenceBoolean(Pointer playbackInfo, int index, String text) throws WinRtInterop.HResultException {
      Pointer reference = getObject(playbackInfo, index, text);
      if (reference == null) {
         return -1;
      } else {
         int referenceBoolean;
         try {
            referenceBoolean = getBoolean(reference, 6, text + ".Value") ? 1 : 0;
         } finally {
            release(reference);
         }

         return referenceBoolean;
      }
   }

   @Nullable
   static Pointer awaitObject(Pointer pointer, long timeout, String text) throws WinRtInterop.HResultException {
      Pointer awaitObjectPointer;
      try {
         waitFor(pointer, timeout, text);
         PointerByReference pointerByReference = new PointerByReference();
         check(call(pointer, 8, pointerByReference), text + " results");
         awaitObjectPointer = pointerByReference.getValue();
      } finally {
         release(pointer);
      }

      return awaitObjectPointer;
   }

   static boolean awaitBoolean(Pointer pointer, long timeout, String text) throws WinRtInterop.HResultException {
      boolean result;
      try {
         waitFor(pointer, timeout, text);
         ByteByReference byteByReference = new ByteByReference();
         check(call(pointer, 8, byteByReference), text + " results");
         result = byteByReference.getValue() != 0;
      } finally {
         release(pointer);
      }

      return result;
   }

   private static void waitFor(Pointer pointer, long timeout, String text) throws WinRtInterop.HResultException {
      Pointer asyncInfo = queryInterface(pointer, IID_ASYNC_INFO);

      try {
         long deadline = System.nanoTime() + timeout * 1000000L;
         IntByReference intByReference = new IntByReference();
         int spins = 0;

         while (true) {
            check(call(asyncInfo, 7, intByReference), text + " status");
            int state = intByReference.getValue();
            if (state == 1) {
               return;
            }

            if (state == 2 || state == 3) {
               IntByReference error = new IntByReference();
               call(asyncInfo, 8, error);
               throw new WinRtInterop.HResultException(text, state == 2 ? -2147023673 : error.getValue());
            }

            if (System.nanoTime() > deadline) {
               call(asyncInfo, 9);
               throw new WinRtInterop.HResultException(text + " (timed out)", -2147023436);
            }

            if (spins < 20) {
               Thread.onSpinWait();
            } else {
               try {
                  Thread.sleep(1L);
               } catch (InterruptedException interruptedException) {
                  Thread.currentThread().interrupt();
                  call(asyncInfo, 9);
                  throw new WinRtInterop.HResultException(text + " (interrupted)", -2147023673);
               }
            }

            spins++;
         }
      } finally {
         release(asyncInfo);
      }
   }

   static Memory guid(String text) {
      String hex = text.replace("-", "");
      Memory memory = new Memory(16L);
      memory.setInt(0L, (int)Long.parseLong(hex.substring(0, 8), 16));
      memory.setShort(4L, (short)Integer.parseInt(hex.substring(8, 12), 16));
      memory.setShort(6L, (short)Integer.parseInt(hex.substring(12, 16), 16));

      for (int i = 0; i < 8; i++) {
         memory.setByte(8 + i, (byte)Integer.parseInt(hex.substring(16 + i * 2, 18 + i * 2), 16));
      }

      return memory;
   }

   static Pointer hstring(String text) throws WinRtInterop.HResultException {
      char[] chars = text.toCharArray();
      Memory memory = new Memory((chars.length + 1) * 2L);
      memory.write(0L, chars, 0, chars.length);
      memory.setChar(chars.length * 2L, '\u0000');
      PointerByReference pointerByReference = new PointerByReference();
      check(CREATE_STRING.invokeInt(new Object[]{memory, chars.length, pointerByReference}), "WindowsCreateString");
      return pointerByReference.getValue();
   }

   static String string(@Nullable Pointer hString) {
      if (hString == null) {
         return "";
      } else {
         IntByReference intByReference = new IntByReference();
         Pointer pointer = STRING_BUFFER.invokePointer(new Object[]{hString, intByReference});
         return pointer != null && intByReference.getValue() > 0 ? new String(pointer.getCharArray(0L, intByReference.getValue())) : "";
      }
   }

   static void deleteString(@Nullable Pointer hString) {
      if (hString != null) {
         DELETE_STRING.invokeInt(new Object[]{hString});
      }
   }

   static String taskString(@Nullable Pointer pointer) {
      if (pointer == null) {
         return "";
      } else {
         String wideString;
         try {
            wideString = pointer.getWideString(0L);
         } finally {
            CO_TASK_MEM_FREE.invoke(new Object[]{pointer});
         }

         return wideString;
      }
   }

   static long preciseFileTime() {
      LongByReference longByReference = new LongByReference();
      PRECISE_TIME.invoke(new Object[]{longByReference});
      return longByReference.getValue();
   }

   static Pointer streamOver(Pointer openedStream) throws WinRtInterop.HResultException {
      PointerByReference pointerByReference = new PointerByReference();
      check(STREAM_OVER_RANDOM_ACCESS.invokeInt(new Object[]{openedStream, IID_STREAM, pointerByReference}), "CreateStreamOverRandomAccessStream");
      return nonNull(pointerByReference.getValue(), "CreateStreamOverRandomAccessStream");
   }

   static final class HResultException extends Exception {
      final int hr;

      HResultException(String text, int hr) {
         super(String.format(Locale.ROOT, "%s failed: 0x%08X", text, hr));
         this.hr = hr;
      }
   }
}
