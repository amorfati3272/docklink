/*
   Android FreeRDP JNI Wrapper

   Copyright 2013 Thincast Technologies GmbH, Author: Martin Fleisz

   This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
   If a copy of the MPL was not distributed with this file, You can obtain one at
   http://mozilla.org/MPL/2.0/.
*/

// Modified for DockLink. Single-session JNI bridge.
package com.freerdp.freerdpcore.services;

import android.content.Context;
import android.graphics.Bitmap;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class LibFreeRDP {
    public interface Listener {
        void connected(boolean ready);
        void ended(String failure, String fingerprint);
    }

    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static long handle;
    private static Listener listener;
    private static boolean ready, stopping;
    private static String pin, rejected;
    private static Bitmap image;
    private static Runnable redraw;
    private static volatile Boolean nativeAvailable;
    private static volatile String nativeLoadError;

    private static boolean hasBundledLibrary(ClassLoader loader, String libName) {
        if (loader instanceof dalvik.system.BaseDexClassLoader) {
            try {
                return ((dalvik.system.BaseDexClassLoader) loader).findLibrary(libName) != null;
            } catch (LinkageError | RuntimeException ignored) {
                return false;
            }
        }
        return false;
    }

    public static synchronized boolean isNativeAvailable() {
        if (nativeAvailable != null) {
            return nativeAvailable;
        }
        ClassLoader loader = LibFreeRDP.class.getClassLoader();
        boolean usesDexClassLoader = loader instanceof dalvik.system.BaseDexClassLoader;
        if (usesDexClassLoader && !hasBundledLibrary(loader, "freerdp-android")) {
            nativeAvailable = Boolean.FALSE;
            nativeLoadError = "FreeRDP JNI unavailable. Check the installed ABI and native dependencies.";
            return false;
        }
        if (usesDexClassLoader) {
            String[] deps = {"c++_shared", "crypto", "ssl", "winpr3", "freerdp3", "freerdp-client3"};
            for (String dep : deps) {
                if (!hasBundledLibrary(loader, dep)) {
                    continue;
                }
                try {
                    System.loadLibrary(dep);
                } catch (LinkageError | RuntimeException ignored) {
                    // Optional/bundled dependency may already be static or loaded transitively.
                }
            }
        }
        try {
            System.loadLibrary("freerdp-android");
            nativeAvailable = Boolean.TRUE;
            nativeLoadError = null;
        } catch (LinkageError | RuntimeException e) {
            nativeAvailable = Boolean.FALSE;
            String detail = e.getMessage();
            nativeLoadError = (detail != null && !detail.isEmpty())
                ? "FreeRDP JNI unavailable (" + detail + "). Check the installed ABI and native dependencies."
                : "FreeRDP JNI unavailable. Check the installed ABI and native dependencies.";
        }
        return nativeAvailable;
    }

    public static synchronized String getNativeLoadError() {
        if (nativeAvailable == null) {
            isNativeAvailable();
        }
        return nativeLoadError;
    }

    public static synchronized void start(Context context, String[] args, String trusted, Listener sink) {
        if (listener != null) {
            sink.ended("Previous desktop is closing. Retry in a moment.", null);
            return;
        }
        if (!isNativeAvailable()) {
            String msg = nativeLoadError != null
                ? nativeLoadError
                : "FreeRDP JNI unavailable. Check the installed ABI and native dependencies.";
            sink.ended(msg, null);
            return;
        }
        listener = sink;
        pin = trusted;
        rejected = null;
        stopping = ready = false;
        worker.execute(() -> open(context, args));
    }

    private static synchronized void open(Context context, String[] args) {
        try {
            if (stopping) { clear(null); return; }
            if (!isNativeAvailable()) {
                clear(nativeLoadError != null ? nativeLoadError : "FreeRDP JNI unavailable. Check the installed ABI and native dependencies.");
                return;
            }
            handle = freerdp_new(context);
            if (handle == 0 || !freerdp_parse_arguments(handle, args) || !freerdp_connect(handle))
                clear("FreeRDP could not start. Check the connection options.");
        } catch (LinkageError | RuntimeException e) {
            String detail = e.getMessage();
            clear((detail != null && !detail.isEmpty())
                ? "FreeRDP JNI unavailable (" + detail + "). Check the installed ABI and native dependencies."
                : "FreeRDP JNI unavailable. Check the installed ABI and native dependencies.");
        } finally {
            java.util.Arrays.fill(args, null);
        }
    }

    public static synchronized void stop(Listener sink) {
        if (listener != sink || stopping) return;
        stopping = true;
        ready = false;
        if (handle != 0) freerdp_disconnect(handle);
    }

    // Native terminal callbacks arrive on the session thread. Join it off that thread.
    private static synchronized void finish(long id, boolean failed) {
        if (id != handle) return;
        ready = false;
        String error = failed && !stopping ? "FreeRDP connection failed. Check host and credentials." : null;
        long old = handle;
        handle = 0;
        worker.execute(() -> {
            freerdp_free(old);
            synchronized (LibFreeRDP.class) { clear(error); }
        });
    }

    private static void clear(String error) {
        long old = handle;
        handle = 0;
        if (old != 0) freerdp_free(old);
        image = null;
        pin = null;
        Listener sink = listener;
        listener = null;
        if (sink != null) sink.ended(error, rejected);
    }

    private static synchronized int verify(long id, String fingerprint) {
        if (id != handle || stopping || fingerprint == null || fingerprint.trim().isEmpty()) return 0;
        if (fingerprint.equals(pin)) return 2; // accept for this connection only
        rejected = fingerprint;
        return 0;
    }

    private static synchronized void status(long id, boolean connected) {
        if (id != handle || stopping) return;
        ready = connected;
        Listener sink = listener;
        if (sink != null) sink.connected(connected);
    }

    public static synchronized void observe(Runnable callback) { redraw = callback; }
    public static synchronized Bitmap frame() { return image; }

    private static synchronized void resize(long id, int w, int h) {
        if (id != handle || stopping) return;
        image = null;
        if (w > 0 && h > 0 && w <= 8192 && h <= 8192 && (long)w*h <= 8388608)
            image = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    }

    private static synchronized void update(long id, int x, int y, int w, int h) {
        if (id != handle || stopping || image == null || x < 0 || y < 0 || w <= 0 || h <= 0 ||
            w > image.getWidth()-x || h > image.getHeight()-y) return;
        if (freerdp_update_graphics(id, image, x, y, w, h) && redraw != null) redraw.run();
    }

    public static synchronized boolean pointer(int x, int y, int flags) {
        return ready && freerdp_send_cursor_event(handle, x, y, flags);
    }

    public static synchronized boolean key(int vk) {
        if (!ready) return false;
        return freerdp_send_key_event(handle, vk, true) && freerdp_send_key_event(handle, vk, false);
    }

    public static synchronized boolean type(String text) {
        if (!ready || !freerdp_is_unicode_input_supported(handle)) return false;
        for (char c : text.toCharArray()) {
            if (!freerdp_send_unicodekey_event(handle, c, true) ||
                !freerdp_send_unicodekey_event(handle, c, false)) return false;
        }
        return true;
    }

    private static native boolean freerdp_has_h264();
    private static native boolean freerdp_has_camera_redirection();
    private static native String freerdp_get_jni_version();
    private static native String freerdp_get_version();
    private static native String freerdp_get_build_revision();
    private static native String freerdp_get_build_config();
    private static native long freerdp_new(Context context);
    private static native void freerdp_free(long inst);
    private static native boolean freerdp_parse_arguments(long inst, String[] args);
    private static native boolean freerdp_connect(long inst);
    private static native boolean freerdp_disconnect(long inst);
    private static native void freerdp_set_foreground(long inst, boolean foreground);
    private static native boolean freerdp_update_graphics(long inst, Bitmap bitmap, int x, int y, int width, int height);
    private static native boolean freerdp_send_cursor_event(long inst, int x, int y, int flags);
    private static native boolean freerdp_send_key_event(long inst, int keycode, boolean down);
    private static native boolean freerdp_send_unicodekey_event(long inst, int keycode, boolean down);
    private static native boolean freerdp_send_key_as_unicode_event(long inst, int keycode, String text, int modmask, boolean down);
    private static native boolean freerdp_is_unicode_input_supported(long inst);
    private static native boolean freerdp_send_clipboard_data(long inst, String data);
    private static native boolean freerdp_send_clipboard_html_data(long inst, String text, String html);
    private static native boolean freerdp_send_clipboard_image_data(long inst, byte[] data, String mimeType);
    private static native boolean freerdp_send_monitor_layout(long inst, int width, int height);
    private static native String freerdp_get_last_error_string(long inst);

    private static void OnConnectionSuccess(long inst) { status(inst, true); }
    private static void OnConnectionFailure(long inst) { finish(inst, true); }
    private static void OnPreConnect(long inst) {}
    private static void OnDisconnecting(long inst) {}
    private static void OnDisconnected(long inst) { finish(inst, false); }
    private static void OnSettingsChanged(long inst, int width, int height, int bpp) { resize(inst, width, height); }
    private static boolean OnAuthenticate(long inst, StringBuilder username, StringBuilder domain, StringBuilder password) { return false; }
    private static boolean OnGatewayAuthenticate(long inst, StringBuilder username, StringBuilder domain, StringBuilder password) { return false; }
    private static int OnVerifyCertificateEx(long inst, String host, long port, String commonName, String subject, String issuer, String fingerprint, long flags) { return verify(inst, fingerprint); }
    private static int OnVerifyChangedCertificateEx(long inst, String host, long port, String commonName, String subject, String issuer, String fingerprint, String oldSubject, String oldIssuer, String oldFingerprint, long flags) { return verify(inst, fingerprint); }
    private static boolean OnExperimentalFeature(long inst, int feature) { return false; }
    private static void OnGraphicsUpdate(long inst, int x, int y, int width, int height) { update(inst, x, y, width, height); }
    private static void OnGraphicsResize(long inst, int width, int height, int bpp) { resize(inst, width, height); }
    private static void OnRemoteClipboardChanged(long inst, String data) {}
    private static void OnRemoteClipboardHtmlChanged(long inst, String text, String html) {}
    private static void OnRemoteClipboardImageChanged(long inst, byte[] data) {}
    private static void OnPointerSet(long inst, int[] pixels, int width, int height, int hotX, int hotY) {}
    private static void OnPointerSetNull(long inst) {}
    private static void OnReconnecting(long inst) { status(inst, false); }
    private static void OnPointerSetDefault(long inst) {}
    private static void OnRailWindowUpdate(long inst, long windowId, int width, int height, int[] pixels) {}
    private static void OnRailWindowMove(long inst, long windowId, int x, int y, int w, int h) {}
    private static void OnRailWindowHide(long inst, long windowId) {}
    private static void OnRailWindowDestroy(long inst, long windowId) {}
    private static void OnRailSessionEnd(long inst) {}
    private static void OnRailMonitoredDesktop(long inst, long[] windowIds, long activeWindowId) {}
}
