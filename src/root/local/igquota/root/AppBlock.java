package local.igquota.root;

import android.os.IBinder;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import local.igquota.core.Site;

final class AppBlock {
    private static final String PACKAGE = Site.APP_PACKAGE;
    private final File marker = Fileset.file("app-suspension-owned");
    private Object service;
    private Method info;
    private Method suspendingPackage;
    private String appliedMessage;

    private void connect() throws Exception {
        Class<?> api = Class.forName("android.content.pm.IPackageManager");
        Class<?> manager = Class.forName("android.os.ServiceManager");
        IBinder binder = (IBinder) manager.getMethod("getService", String.class).invoke(null, "package");
        info = api.getMethod("getApplicationInfo", String.class, long.class, int.class);
        suspendingPackage = api.getMethod("getSuspendingPackage", String.class, int.class);
        service = Class.forName(api.getName() + "$Stub").getMethod("asInterface", IBinder.class)
            .invoke(null, binder);
        if (service == null) throw new IOException("Package manager unavailable");
    }

    private String owner() throws Exception {
        return (String) suspendingPackage.invoke(service, PACKAGE, 0);
    }

    void verifyAccess() throws Exception {
        connect();
        if (info.invoke(service, Policy.PKG, 0L, 0) == null)
            throw new IOException("Package manager cannot see Chrome for user 0");
        suspendingPackage.invoke(service, Policy.PKG, 0);
    }

    String apply(boolean block, String message) throws Exception {
        if (!block && !marker.exists()) return "off";
        if (service == null) connect();
        if (info.invoke(service, PACKAGE, 0L, 0) == null) {
            clearMarker();
            return block ? "absent" : "off";
        }
        String owner = owner();
        if (block) {
            if (owner != null && !owner.equals("root")) return "external";
            if (!marker.exists()) {
                if (owner != null) return "external";
                if (!marker.createNewFile()) throw new IOException("Suspension marker unavailable");
            }
            if (!"root".equals(owner) || !message.equals(appliedMessage)) {
                run(true, message);
                if (!"root".equals(owner())) return "error";
                appliedMessage = message;
            }
            return "set";
        }
        // The command only removes the suspension belonging to the root caller.
        run(false, "");
        if ("root".equals(owner())) return "error";
        clearMarker();
        return "off";
    }

    private void clearMarker() throws IOException {
        if (marker.exists() && !marker.delete()) throw new IOException("Suspension marker could not be removed");
        appliedMessage = null;
    }

    private static void run(boolean suspend, String message) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("/system/bin/cmd");
        command.add("package");
        command.add(suspend ? "suspend" : "unsuspend");
        command.add("--user");
        command.add("0");
        if (suspend) {
            command.add("--dialogMessage");
            command.add(message);
        }
        command.add(PACKAGE);
        Process process = new ProcessBuilder(command)
            .redirectOutput(new File("/dev/null")).redirectError(new File("/dev/null")).start();
        if (!process.waitFor(3, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("Package manager command timed out");
        }
        if (process.exitValue() != 0) throw new IOException("Package manager command failed");
    }
}
