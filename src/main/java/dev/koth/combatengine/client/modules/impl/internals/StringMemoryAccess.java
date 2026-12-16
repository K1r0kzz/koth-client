package dev.koth.combatengine.client.modules.impl.internals;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

public record StringMemoryAccess(Object unsafe, Method objectFieldOffset, Method staticFieldOffset, Method staticFieldBase, Method getObject, Method putObject) {
   public static StringMemoryAccess create() {
      try {
         Class<?> type = Class.forName("sun.misc.Unsafe");
         Field singleton = type.getDeclaredField("theUnsafe");
         if (!singleton.trySetAccessible()) {
            return null;
         } else {
            Object instance = singleton.get(null);
            return new StringMemoryAccess(
               instance,
               type.getMethod("objectFieldOffset", Field.class),
               type.getMethod("staticFieldOffset", Field.class),
               type.getMethod("staticFieldBase", Field.class),
               type.getMethod("getObject", Object.class, long.class),
               type.getMethod("putObject", Object.class, long.class, Object.class)
            );
         }
      } catch (RuntimeException | ReflectiveOperationException var3) {
         return null;
      }
   }

   public void clearReference(Field field, Object owner) {
      try {
         boolean isStatic = Modifier.isStatic(field.getModifiers());
         Object base = isStatic ? this.staticFieldBase.invoke(this.unsafe, field) : owner;
         Method offsetQuery = isStatic ? this.staticFieldOffset : this.objectFieldOffset;
         long offset = (Long)offsetQuery.invoke(this.unsafe, field);
         this.putObject.invoke(this.unsafe, base, offset, null);
      } catch (RuntimeException | ReflectiveOperationException var8) {
      }
   }

   public void clearString(String string) {
      if (string != null && !string.isEmpty()) {
         try {
            Field value = String.class.getDeclaredField("value");
            long offset = (Long)this.objectFieldOffset.invoke(this.unsafe, value);
            Object storage = this.getObject.invoke(this.unsafe, string, offset);
            if (storage instanceof byte[] bytes) {
               Arrays.fill(bytes, (byte)0);
            } else if (storage instanceof char[] characters) {
               Arrays.fill(characters, '\u0000');
            }
         } catch (RuntimeException | ReflectiveOperationException var8) {
         }
      }
   }
}
