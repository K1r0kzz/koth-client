package dev.koth.combatengine.client.render;

import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class NativeMemoryWrites {
   private NativeMemoryWrites() {
   }

   public static void putMatrix4f(long address, Matrix4f matrix) {
      MemoryUtil.memPutFloat(address, matrix.m00());
      MemoryUtil.memPutFloat(address + 4L, matrix.m01());
      MemoryUtil.memPutFloat(address + 8L, matrix.m02());
      MemoryUtil.memPutFloat(address + 12L, matrix.m03());
      MemoryUtil.memPutFloat(address + 16L, matrix.m10());
      MemoryUtil.memPutFloat(address + 20L, matrix.m11());
      MemoryUtil.memPutFloat(address + 24L, matrix.m12());
      MemoryUtil.memPutFloat(address + 28L, matrix.m13());
      MemoryUtil.memPutFloat(address + 32L, matrix.m20());
      MemoryUtil.memPutFloat(address + 36L, matrix.m21());
      MemoryUtil.memPutFloat(address + 40L, matrix.m22());
      MemoryUtil.memPutFloat(address + 44L, matrix.m23());
      MemoryUtil.memPutFloat(address + 48L, matrix.m30());
      MemoryUtil.memPutFloat(address + 52L, matrix.m31());
      MemoryUtil.memPutFloat(address + 56L, matrix.m32());
      MemoryUtil.memPutFloat(address + 60L, matrix.m33());
   }

   public static void putFloat3(long address, float x, float y, float z) {
      MemoryUtil.memPutFloat(address, x);
      MemoryUtil.memPutFloat(address + 4L, y);
      MemoryUtil.memPutFloat(address + 8L, z);
   }

   public static void putFloat2(long address, float x, float y) {
      MemoryUtil.memPutFloat(address, x);
      MemoryUtil.memPutFloat(address + 4L, y);
   }

   public static void putFloat4(long address, float x, float y, float z, float w) {
      MemoryUtil.memPutFloat(address, x);
      MemoryUtil.memPutFloat(address + 4L, y);
      MemoryUtil.memPutFloat(address + 8L, z);
      MemoryUtil.memPutFloat(address + 12L, w);
   }

   public static void putInt(long address, int value) {
      MemoryUtil.memPutInt(address, value);
   }

   public static void putInt2(long address, int x, int y) {
      MemoryUtil.memPutInt(address, x);
      MemoryUtil.memPutInt(address + 4L, y);
   }

   public static void putInt3(long address, int x, int y, int z) {
      MemoryUtil.memPutInt(address, x);
      MemoryUtil.memPutInt(address + 4L, y);
      MemoryUtil.memPutInt(address + 8L, z);
   }

   public static void putFloat(long address, float value) {
      MemoryUtil.memPutFloat(address, value);
   }

   public static void copy(long sourceAddress, long destinationAddress, long byteCount) {
      MemoryUtil.memCopy(sourceAddress, destinationAddress, byteCount);
   }

   public static void fill(long address, byte value, long byteCount) {
      MemoryUtil.memSet(address, value, byteCount);
   }
}
