package android.content.pm;

import android.os.IBinder;

public interface IPackageManager extends IBinder {
    Object getApplicationInfo(String name, long flags, int user);
    String getSuspendingPackage(String name, int user);

    class Stub implements IPackageManager {
        public static final Stub binder = new Stub();
        public boolean chromePresent = true;
        public boolean suspensionChecked;

        public static IPackageManager asInterface(IBinder binder) {
            return (IPackageManager) binder;
        }

        @Override public Object getApplicationInfo(String name, long flags, int user) {
            requireChrome(name, user);
            return chromePresent ? new Object() : null;
        }

        @Override public String getSuspendingPackage(String name, int user) {
            requireChrome(name, user);
            suspensionChecked = true;
            return null;
        }

        private static void requireChrome(String name, int user) {
            if (!"com.android.chrome".equals(name) || user != 0) throw new AssertionError();
        }
    }
}
