package dev.koth.combatengine.client.modules.impl.internals;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.security.ProtectionDomain;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Supplier;

public final class ClientStringCleanup {
   private final Class<?> applicationClass;

   public ClientStringCleanup(Class<?> applicationClass) {
      this.applicationClass = applicationClass;
   }

   public List<ClientCleanupAction> collectActions(Class<?> nameAssignmentsClass, Supplier<?> dashboard, Supplier<?> hud) {
      StringMemoryAccess memory = StringMemoryAccess.create();
      if (memory == null) {
         return new ArrayList<>();
      } else {
         Set<Object> seenObjects = Collections.newSetFromMap(new IdentityHashMap<>());
         Set<Class<?>> seenClasses = Collections.newSetFromMap(new IdentityHashMap<>());
         List<ClientCleanupAction> actions = new ArrayList<>();
         Deque<Object> queue = new ArrayDeque<>();
         collectFields(this.applicationClass, null, memory, seenClasses, actions, queue);
         collectFields(nameAssignmentsClass, null, memory, seenClasses, actions, queue);
         enqueue(queue, dashboard.get());
         enqueue(queue, hud.get());

         while (!queue.isEmpty()) {
            Object object = queue.removeFirst();
            if (!(object instanceof String) && seenObjects.add(object)) {
               Class<?> type = object.getClass();
               if (type.isArray()) {
                  collectArray(object, actions, queue);
               } else if (object instanceof Map<?, ?> map) {
                  collectMap(map, actions, queue);
               } else if (object instanceof Collection<?> collection) {
                  collectCollection(collection, actions, queue);
               } else if (object instanceof Optional<?> optional) {
                  optional.ifPresent(value -> enqueue(queue, value));
               } else if (this.belongsToApplication(type)) {
                  for (Class<?> current = type; current != null && this.belongsToApplication(current); current = current.getSuperclass()) {
                     collectFields(current, object, memory, seenClasses, actions, queue);
                  }
               }
            }
         }

         return actions;
      }
   }

   public static void clearStrings(Collection<String> strings) {
      StringMemoryAccess memory = StringMemoryAccess.create();
      if (memory != null) {
         for (String string : strings) {
            memory.clearString(string);
         }
      }
   }

   private static void collectFields(
      Class<?> type, Object object, StringMemoryAccess memory, Set<Class<?>> seenClasses, List<ClientCleanupAction> actions, Deque<Object> queue
   ) {
      boolean firstClassVisit = seenClasses.add(type);

      for (Field field : type.getDeclaredFields()) {
         boolean isStatic = Modifier.isStatic(field.getModifiers());
         if ((!isStatic || firstClassVisit) && (isStatic || object != null) && field.trySetAccessible()) {
            Object owner = isStatic ? null : object;

            try {
               Object value = field.get(owner);
               if (value instanceof String) {
                  actions.add(() -> memory.clearReference(field, owner));
               } else {
                  enqueue(queue, value);
               }
            } catch (IllegalAccessException var14) {
            }
         }
      }
   }

   private static void collectArray(Object array, List<ClientCleanupAction> actions, Deque<Object> queue) {
      if (!array.getClass().getComponentType().isPrimitive()) {
         boolean containsStrings = false;
         int index = 0;

         for (int length = Array.getLength(array); index < length; index++) {
            Object value = Array.get(array, index);
            if (value instanceof String) {
               containsStrings = true;
            } else {
               enqueue(queue, value);
            }
         }

         if (containsStrings) {
            actions.add(() -> {
               for (int indexx = 0; indexx < Array.getLength(array); indexx++) {
                  if (Array.get(array, indexx) instanceof String) {
                     Array.set(array, indexx, null);
                  }
               }
            });
         }
      }
   }

   private static void collectCollection(Collection<?> collection, List<ClientCleanupAction> actions, Deque<Object> queue) {
      boolean containsStrings = false;

      for (Object value : collection) {
         if (value instanceof String) {
            containsStrings = true;
         } else {
            enqueue(queue, value);
         }
      }

      if (containsStrings) {
         actions.add(() -> {
            try {
               collection.removeIf(String.class::isInstance);
            } catch (RuntimeException var2) {
            }
         });
      }
   }

   private static void collectMap(Map<?, ?> map, List<ClientCleanupAction> actions, Deque<Object> queue) {
      boolean containsStrings = false;

      for (Entry<?, ?> entry : map.entrySet()) {
         Object key = entry.getKey();
         Object value = entry.getValue();
         containsStrings |= key instanceof String || value instanceof String;
         if (!(key instanceof String)) {
            enqueue(queue, key);
         }

         if (!(value instanceof String)) {
            enqueue(queue, value);
         }
      }

      if (containsStrings) {
         actions.add(() -> {
            try {
               map.entrySet().removeIf(entryx -> entryx.getKey() instanceof String || entryx.getValue() instanceof String);
            } catch (RuntimeException var2) {
            }
         });
      }
   }

   private boolean belongsToApplication(Class<?> type) {
      if (type.getClassLoader() != this.applicationClass.getClassLoader()) {
         return false;
      } else {
         try {
            ProtectionDomain applicationDomain = this.applicationClass.getProtectionDomain();
            ProtectionDomain candidateDomain = type.getProtectionDomain();
            if (candidateDomain == applicationDomain) {
               return true;
            } else {
               return applicationDomain != null && candidateDomain != null && applicationDomain.getCodeSource() != null
                  ? applicationDomain.getCodeSource().equals(candidateDomain.getCodeSource())
                  : false;
            }
         } catch (SecurityException var4) {
            return false;
         }
      }
   }

   private static void enqueue(Deque<Object> queue, Object object) {
      if (object != null) {
         queue.addLast(object);
      }
   }
}
