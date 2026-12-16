package dev.koth.combatengine.client.event;

import dev.koth.combatengine.client.KothCombatClient;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class EventBus {
   private static final Lookup lookup = MethodHandles.lookup();
   private static final MethodType subscriberType = MethodType.methodType(void.class, Event.class);
   private static final MethodHandle[] emptySubscribers = new MethodHandle[0];
   private static final Map<Class<?>, SortedMap<EventPriority, LinkedHashMap<Object, MethodHandle[]>>> subscribersByPriority = new LinkedHashMap<>();
   private static final Map<Object, Boolean> registeredOwners = new ConcurrentHashMap<>();
   private static final Map<Class<?>, MethodHandle[]> dispatchCache = new ConcurrentHashMap<>();
   private static final Map<Class<?>, ConcurrentHashMap<Object, Consumer<Event>>> functionalSubscribers = new ConcurrentHashMap<>();

   public static void register(Object owner) {
      if (!KothCombatClient.eventsDisabled) {
         if (owner != null && registeredOwners.putIfAbsent(owner, Boolean.TRUE) == null) {
            synchronized (EventBus.class) {
               for (Method method : owner.getClass().getDeclaredMethods()) {
                  Class<?>[] parameters = method.getParameterTypes();
                  if (parameters.length == 1 && Event.class.isAssignableFrom(parameters[0]) && method.isAnnotationPresent(Subscribe.class)) {
                     method.setAccessible(true);

                     MethodHandle subscriber;
                     try {
                        subscriber = lookup.unreflect(method).bindTo(owner).asType(subscriberType);
                     } catch (IllegalAccessException var13) {
                        var13.printStackTrace();
                        continue;
                     }

                     EventPriority priority = method.getAnnotation(Subscribe.class).priority();
                     Map<Object, MethodHandle[]> owners = subscribersByPriority.computeIfAbsent(parameters[0], eventType -> new TreeMap<>())
                        .computeIfAbsent(priority, eventPriority -> new LinkedHashMap<>());
                     MethodHandle[] previous = owners.get(owner);
                     if (previous == null) {
                        owners.put(owner, new MethodHandle[]{subscriber});
                     } else {
                        MethodHandle[] next = new MethodHandle[previous.length + 1];
                        System.arraycopy(previous, 0, next, 0, previous.length);
                        next[previous.length] = subscriber;
                        owners.put(owner, next);
                     }

                     rebuildDispatchCache(parameters[0]);
                  }
               }
            }
         }
      }
   }

   public static void unregister(Object owner) {
      if (registeredOwners.remove(owner) != null) {
         synchronized (EventBus.class) {
            for (Entry<Class<?>, SortedMap<EventPriority, LinkedHashMap<Object, MethodHandle[]>>> entry : subscribersByPriority.entrySet()) {
               boolean changed = false;

               for (LinkedHashMap<Object, MethodHandle[]> owners : entry.getValue().values()) {
                  changed |= owners.remove(owner) != null;
               }

               if (changed) {
                  rebuildDispatchCache(entry.getKey());
               }
            }
         }
      }
   }

   private static void rebuildDispatchCache(Class<?> eventType) {
      SortedMap<EventPriority, LinkedHashMap<Object, MethodHandle[]>> priorities = subscribersByPriority.get(eventType);
      if (priorities == null) {
         dispatchCache.remove(eventType);
      } else {
         ArrayList<MethodHandle> subscribers = new ArrayList<>();

         for (LinkedHashMap<Object, MethodHandle[]> owners : priorities.values()) {
            for (MethodHandle[] methods : owners.values()) {
               for (MethodHandle method : methods) {
                  subscribers.add(method);
               }
            }
         }

         if (subscribers.isEmpty()) {
            dispatchCache.remove(eventType);
         } else {
            dispatchCache.put(eventType, subscribers.toArray(emptySubscribers));
         }
      }
   }

   public static <T extends Event> void registerCallback(Class<T> eventType, Object owner, Consumer<T> callback) {
      functionalSubscribers.computeIfAbsent(eventType, type -> new ConcurrentHashMap<>()).put(owner, (Consumer) callback);
   }

   public static void unregisterCallbacks(Object owner) {
      for (ConcurrentHashMap<Object, Consumer<Event>> callbacks : functionalSubscribers.values()) {
         callbacks.remove(owner);
      }
   }

   public static boolean hasSubscribers(Class<? extends Event> eventType) {
      if (dispatchCache.containsKey(eventType)) {
         return true;
      } else {
         ConcurrentHashMap<Object, Consumer<Event>> callbacks = functionalSubscribers.get(eventType);
         return callbacks != null && !callbacks.isEmpty();
      }
   }

   public static boolean post(Event event) {
      if (KothCombatClient.eventsDisabled) {
         return false;
      } else {
         MethodHandle[] methods = dispatchCache.get(event.getClass());
         if (methods != null) {
            for (MethodHandle method : methods) {
               try {
                  method.invokeExact((Event)event);
               } catch (Throwable var7) {
                  var7.printStackTrace();
               }
            }
         }

         ConcurrentHashMap<Object, Consumer<Event>> callbacks = functionalSubscribers.get(event.getClass());
         if (callbacks != null) {
            for (Consumer<Event> callback : callbacks.values()) {
               callback.accept(event);
            }
         }

         return event.cancelled;
      }
   }

   public static void clear() {
      synchronized (EventBus.class) {
         subscribersByPriority.clear();
         dispatchCache.clear();
      }

      registeredOwners.clear();
      functionalSubscribers.clear();
   }
}
