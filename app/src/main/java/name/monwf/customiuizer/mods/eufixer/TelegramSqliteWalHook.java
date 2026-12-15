package name.monwf.customiuizer.mods.eufixer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam;
import name.monwf.customiuizer.MainModule;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHook;
import name.monwf.customiuizer.mods.utils.HookerClassHelper.MethodHookParam;
import name.monwf.customiuizer.mods.utils.ModuleHelper;
import name.monwf.customiuizer.mods.utils.XposedHelpers;

/**
 * Fixes SIGBUS (BUS_ADRERR) crashes in Telegram's storageQueue_0 thread during video playback
 * on F2FS userdata partitions by enabling SQLite WAL_HEAPMEMORY_MODE.
 */
public final class TelegramSqliteWalHook {

    private static final String TAG = "[EuFixer-Telegram] ";

    private TelegramSqliteWalHook() {
    }

    public static void install(final PackageReadyParam lpparam) {
        final String pkg = lpparam.getPackageName();
        if (!"org.telegram.messenger".equals(pkg) && !"org.telegram.messenger.web".equals(pkg)) {
            return;
        }

        final ClassLoader classLoader = lpparam.getClassLoader();
        try {
            final Class<?> sqliteDbClass = XposedHelpers.findClassIfExists(
                "org.telegram.SQLite.SQLiteDatabase",
                classLoader
            );
            final Class<?> stmtClass = XposedHelpers.findClassIfExists(
                "org.telegram.SQLite.SQLitePreparedStatement",
                classLoader
            );
            final Class<?> cursorClass = XposedHelpers.findClassIfExists(
                "org.telegram.SQLite.SQLiteCursor",
                classLoader
            );

            if (sqliteDbClass == null || stmtClass == null) {
                XposedHelpers.log(TAG + "SQLite classes not found in " + pkg);
                return;
            }

            final Field handleField = findLongField(sqliteDbClass);
            if (handleField == null) {
                XposedHelpers.log(TAG + "Could not find sqliteHandle (long) field in SQLiteDatabase");
                return;
            }

            final Method prepareMethod = stmtClass.getDeclaredMethod("prepare", long.class, String.class);
            prepareMethod.setAccessible(true);
            final Method stepMethod = stmtClass.getDeclaredMethod("step", long.class);
            stepMethod.setAccessible(true);
            final Method finalizeMethod = stmtClass.getDeclaredMethod("finalize", long.class);
            finalizeMethod.setAccessible(true);

            Method colStrMethod = null;
            if (cursorClass != null) {
                try {
                    colStrMethod = cursorClass.getDeclaredMethod("columnStringValue", long.class, int.class);
                    colStrMethod.setAccessible(true);
                } catch (Throwable ignored) {
                }
            }
            final Method finalColStrMethod = colStrMethod;

            final Object stmtReceiver = allocateWithoutConstructor(stmtClass);
            final Object cursorReceiver = cursorClass != null ? allocateWithoutConstructor(cursorClass) : null;

            ModuleHelper.hookAllConstructors(sqliteDbClass, new MethodHook() {
                @Override
                protected void after(MethodHookParam param) throws Throwable {
                    if (!isTelegramWalFixEnabled()) {
                        return;
                    }
                    Object dbInstance = param.getThisObject();
                    if (dbInstance == null) {
                        return;
                    }
                    long sqliteHandle = handleField.getLong(dbInstance);
                    if (sqliteHandle == 0L) {
                        return;
                    }

                    Object[] args = param.getArgs();
                    String dbPath = (args != null && args.length > 0 && args[0] instanceof String)
                        ? (String) args[0]
                        : "unknown";

                    long stmtHandle = 0L;
                    try {
                        stmtHandle = (long) prepareMethod.invoke(
                            stmtReceiver,
                            sqliteHandle,
                            "PRAGMA locking_mode = EXCLUSIVE"
                        );
                        if (stmtHandle != 0L) {
                            stepMethod.invoke(stmtReceiver, stmtHandle);
                            String modeResult = "exclusive";
                            if (finalColStrMethod != null && cursorReceiver != null) {
                                try {
                                    Object res = finalColStrMethod.invoke(cursorReceiver, stmtHandle, 0);
                                    if (res instanceof String) {
                                        modeResult = (String) res;
                                    }
                                } catch (Throwable ignored) {
                                }
                            }
                            XposedHelpers.log(TAG + "Enabled WAL_HEAPMEMORY_MODE (locking_mode="
                                + modeResult + ") on handle=0x" + Long.toHexString(sqliteHandle)
                                + " path=" + dbPath);
                        }
                    } catch (Throwable t) {
                        XposedHelpers.log(TAG + "Failed to set locking_mode=EXCLUSIVE on " + dbPath + ": " + t);
                    } finally {
                        if (stmtHandle != 0L) {
                            try {
                                finalizeMethod.invoke(stmtReceiver, stmtHandle);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
            });

            XposedHelpers.log(TAG + "Hooked org.telegram.SQLite.SQLiteDatabase constructor in " + pkg);
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Failed to install TelegramSqliteWalHook: " + t);
        }
    }

    private static boolean isTelegramWalFixEnabled() {
        return MainModule.mPrefs.getBoolean(EuFixerPrefs.KEY_TELEGRAM_WAL_FIX, false);
    }

    private static Field findLongField(Class<?> clazz) {
        for (Field f : clazz.getDeclaredFields()) {
            if (f.getType() == long.class) {
                f.setAccessible(true);
                return f;
            }
        }
        return null;
    }

    private static Object allocateWithoutConstructor(Class<?> clazz) {
        try {
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            Object unsafe = theUnsafe.get(null);
            Method allocateInstance = unsafeClass.getMethod("allocateInstance", Class.class);
            return allocateInstance.invoke(unsafe, clazz);
        } catch (Throwable t) {
            XposedHelpers.log(TAG + "Unsafe.allocateInstance failed for " + clazz.getName() + ": " + t);
            return null;
        }
    }
}
