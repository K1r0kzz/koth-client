package dev.koth.hud;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;
import org.lwjgl.system.libffi.FFICIF;
import org.lwjgl.system.libffi.LibFFI;

/**
 * Calls into Windows (D3D11, DXGI, DirectComposition, WGL extensions) through libffi, which ships with LWJGL.
 * Every argument is passed as a 64-bit integer: on Windows x64 that is how pointers, handles, UINT, BOOL and
 * enums travel, in registers and on the stack alike. No float arguments are used anywhere.
 */
final class KothNative {
    private static final Map<Integer, FFICIF> CIFS = new HashMap<>();

    private KothNative() {}

    /** Calls a native function and returns rax. Cast to int for HRESULT, BOOL and UINT results. */
    static long call(long function, long... args) {
        if (function == 0) throw new IllegalStateException("Native function missing");
        FFICIF cif = cif(args.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long storage = stack.nmalloc(8, Math.max(1, args.length) * 8);
            PointerBuffer values = stack.mallocPointer(Math.max(1, args.length));
            for (int i = 0; i < args.length; i++) {
                MemoryUtil.memPutLong(storage + i * 8L, args[i]);
                values.put(i, storage + i * 8L);
            }
            ByteBuffer result = stack.calloc(8);
            LibFFI.ffi_call(cif, function, result, values);
            return result.getLong(0);
        }
    }

    /** Calls method {@code slot} of a COM object's vtable, with the object as the first argument. */
    static long com(long object, int slot, long... args) {
        if (object == 0) throw new IllegalStateException("COM object missing");
        long function = MemoryUtil.memGetAddress(MemoryUtil.memGetAddress(object) + slot * 8L);
        long[] all = new long[args.length + 1];
        all[0] = object;
        System.arraycopy(args, 0, all, 1, args.length);
        return call(function, all);
    }

    static int hr(long object, int slot, long... args) {
        return (int) com(object, slot, args);
    }

    static void release(long object) {
        if (object != 0) com(object, 2);
    }

    static void check(int hresult, String what) {
        if (hresult < 0) {
            throw new IllegalStateException(what + " failed (0x" + Integer.toHexString(hresult) + ")");
        }
    }

    /** A GUID in Windows memory layout, from its registry form. */
    static ByteBuffer guid(String text) {
        String[] parts = text.split("-");
        ByteBuffer guid = MemoryUtil.memAlloc(16).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        guid.putInt(0, (int) Long.parseLong(parts[0], 16));
        guid.putShort(4, (short) Integer.parseInt(parts[1], 16));
        guid.putShort(6, (short) Integer.parseInt(parts[2], 16));
        String tail = parts[3] + parts[4];
        for (int i = 0; i < 8; i++) {
            guid.put(8 + i, (byte) Integer.parseInt(tail.substring(i * 2, i * 2 + 2), 16));
        }
        return guid;
    }

    static SharedLibrary library(String name) {
        return APIUtil.apiCreateLibrary(name);
    }

    private static synchronized FFICIF cif(int count) {
        return CIFS.computeIfAbsent(count, n -> {
            FFICIF cif = FFICIF.malloc();
            PointerBuffer types = MemoryUtil.memAllocPointer(Math.max(1, n));
            for (int i = 0; i < n; i++) types.put(i, LibFFI.ffi_type_uint64.address());
            int status = LibFFI.ffi_prep_cif(cif, LibFFI.FFI_DEFAULT_ABI, LibFFI.ffi_type_uint64,
                n == 0 ? null : types);
            if (status != LibFFI.FFI_OK) throw new IllegalStateException("libffi could not prepare a call");
            return cif;
        });
    }
}
