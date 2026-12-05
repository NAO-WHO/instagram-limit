package android.os;
import android.content.pm.IPackageManager;
public class ServiceManager{
    public static IBinder getService(String name){
        if ("package".equals(name)) return IPackageManager.Stub.binder;
        if ("user".equals(name)) return IUserManager.Stub.binder;
        throw new AssertionError(name);
    }
}
