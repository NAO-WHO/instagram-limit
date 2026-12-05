package android.os;
public class ServiceManager{
    public static IBinder getService(String name){return IUserManager.Stub.binder;}
}
