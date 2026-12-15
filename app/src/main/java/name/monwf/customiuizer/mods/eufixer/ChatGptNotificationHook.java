package name.monwf.customiuizer.mods.eufixer;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

/**
 * Restores ChatGPT notification title and body when ChatGPT's SavedAccountNotifications /
 * SavedAccountPreviewCleanup logic replaces the content with a placeholder prompt.
 */
public final class ChatGptNotificationHook {

    private static final String TAG = "[EuFixer-ChatGPT] ";
    public static final String TARGET_PACKAGE = "com.openai.chatgpt";
    private static final String NOTIFICATION_SERVICE_CLASS =
            "com.openai.feature.notification.impl.NotificationService";

    public static final String EXTRA_POSTED_NOTIFICATION_ID =
            "com.openai.feature.notification.extra.POSTED_NOTIFICATION_ID";
    public static final String EXTRA_CONVERSATION_ID =
            "com.openai.notification.CONVERSATION_ID";
    public static final String EXTRA_SAVED_ACCOUNT_PREVIEW =
            "com.openai.notification.SAVED_ACCOUNT_PREVIEW";

    private static final String CACHE_PREFS_NAME = "eufixer_chatgpt_notif_cache";
    private static final String CACHE_PREFS_KEY = "entries_v1";
    private static final int MAX_MEMORY_CACHE_SIZE = 64;
    private static final int MAX_PERSISTED_CACHE_SIZE = 32;
    private static final int BIG_TEXT_THRESHOLD_CHARS = 40;

    private static final AtomicBoolean HOOKS_INSTALLED = new AtomicBoolean(false);
    private static final PreviewCache PREVIEW_CACHE =
            new PreviewCache(MAX_MEMORY_CACHE_SIZE, MAX_PERSISTED_CACHE_SIZE);

    private static volatile Context sAppContext = null;
    private static volatile boolean sPersistedCacheLoaded = false;

    private ChatGptNotificationHook() {
    }

    public static void install(final PackageReadyParam lpparam, final String processName) {
        if (!TARGET_PACKAGE.equals(lpparam.getPackageName()) || !TARGET_PACKAGE.equals(processName)) {
            return;
        }
        if (!HOOKS_INSTALLED.compareAndSet(false, true)) {
            return;
        }

        XposedHelpers.log(TAG + "Installing hooks in " + lpparam.getPackageName());
        hookApplicationContext();
        hookFcmNotificationService(lpparam.getClassLoader());
        hookNotificationManagerNotify();
    }

    private static void hookApplicationContext() {
        try {
            ModuleHelper.findAndHookMethod(
                    Application.class,
                    "onCreate",
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            captureAppContext((Context) param.getThisObject());
                        }
                    }
            );
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook Application.onCreate: " + t);
        }

        try {
            ModuleHelper.findAndHookMethod(
                    ContextWrapper.class,
                    "attachBaseContext",
                    Context.class,
                    new MethodHook() {
                        @Override
                        protected void after(MethodHookParam param) {
                            if (param.getThisObject() instanceof Application) {
                                captureAppContext((Context) param.getThisObject());
                            }
                        }
                    }
            );
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook ContextWrapper.attachBaseContext: " + t);
        }
    }

    private static void captureAppContext(Context context) {
        if (context == null) {
            return;
        }
        Context appCtx = context.getApplicationContext();
        sAppContext = appCtx != null ? appCtx : context;
        ensurePersistedCacheLoaded(sAppContext);
    }

    private static void hookFcmNotificationService(ClassLoader classLoader) {
        Class<?> serviceClass = XposedHelpers.findClassIfExists(NOTIFICATION_SERVICE_CLASS, classLoader);
        if (serviceClass == null) {
            XposedHelpers.log(TAG + "NotificationService class not found");
            return;
        }

        Method targetMethod = findOnMessageReceivedMethod(serviceClass);
        if (targetMethod == null) {
            XposedHelpers.log(TAG + "Could not locate onMessageReceived method on NotificationService");
            return;
        }

        try {
            ModuleHelper.hookMethod(
                    targetMethod,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            if (param.getThisObject() instanceof Service) {
                                captureAppContext((Service) param.getThisObject());
                            }
                            Object[] args = param.getArgs();
                            if (args == null || args.length != 1 || args[0] == null) {
                                return;
                            }
                            PreviewEntry entry = extractPreviewFromRemoteMessage(args[0]);
                            if (entry == null) {
                                return;
                            }
                            Context ctx = sAppContext;
                            ensurePersistedCacheLoaded(ctx);
                            PREVIEW_CACHE.put(entry);
                            persistCache(ctx);
                            XposedHelpers.log(TAG + "Captured FCM payload nid=" + safeId(entry.notificationId)
                                    + " cid=" + safeId(entry.conversationId)
                                    + " titleLen=" + lengthOf(entry.title)
                                    + " bodyLen=" + lengthOf(entry.body));
                        }
                    }
            );
            XposedHelpers.log(TAG + "Hooked NotificationService." + targetMethod.getName());
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook NotificationService." + targetMethod.getName() + ": " + t);
        }
    }

    private static Method findOnMessageReceivedMethod(Class<?> serviceClass) {
        List<Method> candidates = new ArrayList<>();
        for (Method method : serviceClass.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.isBridge() || method.isSynthetic()) {
                continue;
            }
            if (method.getReturnType() != void.class || method.getParameterCount() != 1) {
                continue;
            }
            Class<?> paramType = method.getParameterTypes()[0];
            if (paramType.isPrimitive() || paramType == String.class || paramType == Object.class) {
                continue;
            }
            candidates.add(method);
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }
        for (Method candidate : candidates) {
            if ("onMessageReceived".equals(candidate.getName())) {
                return candidate;
            }
        }
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private static PreviewEntry extractPreviewFromRemoteMessage(Object remoteMessage) {
        Bundle bundle = findBundleField(remoteMessage);
        String notificationId = null;
        String conversationId = null;
        String title = null;
        String body = null;

        if (bundle != null) {
            notificationId = getStringValue(bundle.get("notification_id"));
            conversationId = getStringValue(bundle.get("conversation_id"));
            title = getStringValue(bundle.get("title"));
            body = getStringValue(bundle.get("body"));
        }

        if (isBlank(body)) {
            Map<?, ?> dataMap = invokeDataMapMethod(remoteMessage);
            if (dataMap != null) {
                if (isBlank(notificationId)) {
                    notificationId = getStringValue(dataMap.get("notification_id"));
                }
                if (isBlank(conversationId)) {
                    conversationId = getStringValue(dataMap.get("conversation_id"));
                }
                if (isBlank(title)) {
                    title = getStringValue(dataMap.get("title"));
                }
                body = getStringValue(dataMap.get("body"));
            }
        }

        if (isBlank(body) || (isBlank(notificationId) && isBlank(conversationId))) {
            return null;
        }
        return new PreviewEntry(
                notificationId == null ? "" : notificationId,
                conversationId == null ? "" : conversationId,
                title == null ? "" : title,
                body,
                System.currentTimeMillis()
        );
    }

    private static Bundle findBundleField(Object target) {
        Class<?> clazz = target.getClass();
        while (clazz != null && clazz != Object.class) {
            for (Field field : clazz.getDeclaredFields()) {
                if (Bundle.class.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        Object value = field.get(target);
                        if (value instanceof Bundle) {
                            return (Bundle) value;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            clazz = clazz.getSuperclass();
        }
        return null;
    }

    private static Map<?, ?> invokeDataMapMethod(Object target) {
        Class<?> clazz = target.getClass();
        while (clazz != null && clazz != Object.class) {
            for (Method method : clazz.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0) {
                    continue;
                }
                if (Map.class.isAssignableFrom(method.getReturnType())) {
                    try {
                        method.setAccessible(true);
                        Object value = method.invoke(target);
                        if (value instanceof Map) {
                            return (Map<?, ?>) value;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            clazz = clazz.getSuperclass();
        }
        return null;
    }

    private static void hookNotificationManagerNotify() {
        try {
            ModuleHelper.findAndHookMethod(
                    NotificationManager.class,
                    "notify",
                    String.class,
                    int.class,
                    Notification.class,
                    new MethodHook() {
                        @Override
                        protected void before(MethodHookParam param) {
                            handleNotify(param.getThisObject(), param.getArgs());
                        }
                    }
            );
            XposedHelpers.log(TAG + "Hooked NotificationManager.notify(String, int, Notification)");
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to hook NotificationManager.notify: " + t);
        }
    }

    private static void handleNotify(Object notificationManager, Object[] args) {
        Context ctx = resolveContext(notificationManager);
        if (!isFeatureEnabled()) {
            return;
        }
        if (args == null || args.length < 3 || !(args[2] instanceof Notification)) {
            return;
        }

        Notification original = (Notification) args[2];
        Bundle extras = original.extras;
        if (extras == null) {
            return;
        }

        boolean hasSavedAccountPreview = extras.getBoolean(EXTRA_SAVED_ACCOUNT_PREVIEW, false);
        String notifId = extras.getString(EXTRA_POSTED_NOTIFICATION_ID);
        String convId = extras.getString(EXTRA_CONVERSATION_ID);
        if (isBlank(notifId) && isBlank(convId)) {
            return;
        }

        ensurePersistedCacheLoaded(ctx);
        PreviewEntry cached = PREVIEW_CACHE.find(notifId, convId);

        CharSequence currentTextCs = extras.getCharSequence(Notification.EXTRA_TEXT);
        String currentText = currentTextCs != null ? currentTextCs.toString() : null;
        if (!shouldRestoreNotification(hasSavedAccountPreview, currentText, cached)) {
            return;
        }

        Notification restored = rebuildNotification(ctx, original, cached);
        if (restored != null) {
            args[2] = restored;
            XposedHelpers.log(TAG + "Restored notification nid=" + safeId(notifId)
                    + " cid=" + safeId(convId)
                    + " titleLen=" + lengthOf(cached.title)
                    + " bodyLen=" + lengthOf(cached.body));
        }
    }

    private static Context resolveContext(Object notificationManager) {
        if (sAppContext != null) {
            return sAppContext;
        }
        if (notificationManager != null) {
            try {
                Object field = XposedHelpers.getObjectField(notificationManager, "mContext");
                if (field instanceof Context) {
                    captureAppContext((Context) field);
                    return sAppContext != null ? sAppContext : (Context) field;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Notification rebuildNotification(Context ctx, Notification original, PreviewEntry entry) {
        if (ctx != null) {
            try {
                Notification.Builder builder = Notification.Builder.recoverBuilder(ctx, original);
                if (!isBlank(entry.title)) {
                    builder.setContentTitle(entry.title);
                }
                builder.setContentText(entry.body);
                if (shouldUseBigTextStyle(entry.body)) {
                    builder.setStyle(new Notification.BigTextStyle().bigText(entry.body));
                }
                return builder.build();
            } catch (Throwable t) {
                XposedHelpers.log(TAG + "recoverBuilder failed, falling back to extras mutation: " + t);
            }
        }

        if (!isBlank(entry.title)) {
            original.extras.putCharSequence(Notification.EXTRA_TITLE, entry.title);
        }
        original.extras.putCharSequence(Notification.EXTRA_TEXT, entry.body);
        if (shouldUseBigTextStyle(entry.body)) {
            original.extras.putCharSequence(Notification.EXTRA_BIG_TEXT, entry.body);
        }
        return original;
    }

    private static void ensurePersistedCacheLoaded(Context ctx) {
        if (sPersistedCacheLoaded || ctx == null) {
            return;
        }
        synchronized (PREVIEW_CACHE) {
            if (sPersistedCacheLoaded) {
                return;
            }
            try {
                SharedPreferences sp = ctx.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE);
                String serialized = sp.getString(CACHE_PREFS_KEY, null);
                PREVIEW_CACHE.loadFromSerialized(serialized);
            } catch (Throwable t) {
                XposedHelpers.log(TAG + "Failed to load persisted preview cache: " + t);
            } finally {
                sPersistedCacheLoaded = true;
            }
        }
    }

    private static void persistCache(Context ctx) {
        if (ctx == null) {
            return;
        }
        try {
            String serialized = PREVIEW_CACHE.serialize();
            SharedPreferences sp = ctx.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE);
            sp.edit().putString(CACHE_PREFS_KEY, serialized).apply();
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to persist preview cache: " + t);
        }
    }

    private static boolean isFeatureEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_CHATGPT_NOTIF_PREVIEW, false);
    }

    private static String getStringValue(Object value) {
        return value instanceof String ? (String) value : null;
    }

    private static String safeId(String id) {
        if (isBlank(id)) {
            return "-";
        }
        return id.length() <= 8 ? id : id.substring(0, 8);
    }

    private static int lengthOf(String text) {
        return text == null ? 0 : text.length();
    }

    // ---- Pure Java helpers (unit-testable without Android/Xposed runtime) ----

    public static boolean shouldRestoreNotification(
            boolean hasSavedAccountPreview,
            String currentText,
            PreviewEntry cached
    ) {
        if (hasSavedAccountPreview || cached == null || isBlank(cached.body)) {
            return false;
        }
        return !cached.body.equals(currentText);
    }

    public static boolean shouldUseBigTextStyle(String body) {
        if (isBlank(body)) {
            return false;
        }
        return body.length() > BIG_TEXT_THRESHOLD_CHARS || body.indexOf('\n') >= 0;
    }

    static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static final class PreviewEntry {
        public final String notificationId;
        public final String conversationId;
        public final String title;
        public final String body;
        public final long timestampMs;

        public PreviewEntry(
                String notificationId,
                String conversationId,
                String title,
                String body,
                long timestampMs
        ) {
            this.notificationId = notificationId == null ? "" : notificationId;
            this.conversationId = conversationId == null ? "" : conversationId;
            this.title = title == null ? "" : title;
            this.body = body == null ? "" : body;
            this.timestampMs = timestampMs;
        }
    }

    public static final class PreviewCache {
        private final int maxMemoryEntries;
        private final int maxPersistedEntries;
        private final LinkedHashMap<String, PreviewEntry> byNotificationId;
        private final LinkedHashMap<String, PreviewEntry> byConversationId;
        private final LinkedHashMap<String, PreviewEntry> orderedEntries;

        public PreviewCache(int maxMemoryEntries, int maxPersistedEntries) {
            this.maxMemoryEntries = Math.max(1, maxMemoryEntries);
            this.maxPersistedEntries = Math.max(1, maxPersistedEntries);
            this.byNotificationId = createLruMap(this.maxMemoryEntries);
            this.byConversationId = createLruMap(this.maxMemoryEntries);
            this.orderedEntries = createLruMap(this.maxMemoryEntries);
        }

        private static LinkedHashMap<String, PreviewEntry> createLruMap(final int capacity) {
            return new LinkedHashMap<String, PreviewEntry>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, PreviewEntry> eldest) {
                    return size() > capacity;
                }
            };
        }

        public synchronized void put(PreviewEntry entry) {
            if (entry == null || isBlank(entry.body)) {
                return;
            }
            if (!isBlank(entry.notificationId)) {
                byNotificationId.put(entry.notificationId, entry);
            }
            if (!isBlank(entry.conversationId)) {
                byConversationId.put(entry.conversationId, entry);
            }
            String orderKey = !isBlank(entry.notificationId)
                    ? "nid:" + entry.notificationId
                    : "cid:" + entry.conversationId;
            orderedEntries.put(orderKey, entry);
        }

        public synchronized PreviewEntry find(String notificationId, String conversationId) {
            if (!isBlank(notificationId)) {
                PreviewEntry byNotif = byNotificationId.get(notificationId);
                if (byNotif != null) {
                    return byNotif;
                }
            }
            if (!isBlank(conversationId)) {
                return byConversationId.get(conversationId);
            }
            return null;
        }

        public synchronized int size() {
            return orderedEntries.size();
        }

        public synchronized String serialize() {
            List<PreviewEntry> all = new ArrayList<>(orderedEntries.values());
            int start = Math.max(0, all.size() - maxPersistedEntries);
            StringBuilder sb = new StringBuilder();
            for (int i = start; i < all.size(); i++) {
                PreviewEntry entry = all.get(i);
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(encode(entry.notificationId)).append('\t')
                        .append(encode(entry.conversationId)).append('\t')
                        .append(encode(entry.title)).append('\t')
                        .append(encode(entry.body)).append('\t')
                        .append(entry.timestampMs);
            }
            return sb.toString();
        }

        public synchronized void loadFromSerialized(String serialized) {
            if (isBlank(serialized)) {
                return;
            }
            String[] lines = serialized.split("\n");
            for (String line : lines) {
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\t", 5);
                if (parts.length < 5) {
                    continue;
                }
                try {
                    String nid = decode(parts[0]);
                    String cid = decode(parts[1]);
                    String title = decode(parts[2]);
                    String body = decode(parts[3]);
                    long ts = Long.parseLong(parts[4]);
                    put(new PreviewEntry(nid, cid, title, body, ts));
                } catch (Throwable ignored) {
                }
            }
        }

        private static String encode(String value) {
            byte[] bytes = (value == null ? "" : value).getBytes(StandardCharsets.UTF_8);
            return Base64.getEncoder().encodeToString(bytes);
        }

        private static String decode(String encoded) {
            if (encoded == null || encoded.isEmpty()) {
                return "";
            }
            return new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
        }
    }
}
