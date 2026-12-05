package local.igquota.root;
import android.os.Bundle;
import android.os.IBinder;
import java.util.Arrays;
import java.io.IOException;
import java.lang.reflect.Method;

final class Policy {
    static final String PKG="com.android.chrome", KEY="URLBlocklist", SITE="instagram.com";
    private Object service;
    private Method get,set;
    private void connect() throws Exception {
        Class<?> sm=Class.forName("android.os.ServiceManager");
        IBinder binder=(IBinder)sm.getMethod("getService",String.class).invoke(null,"user");
        Class<?> api=Class.forName("android.os.IUserManager");
        service=Class.forName("android.os.IUserManager$Stub").getMethod("asInterface",IBinder.class).invoke(null,binder);
        get=api.getMethod("getApplicationRestrictionsForUser",String.class,int.class);
        set=api.getMethod("setApplicationRestrictions",String.class,Bundle.class,int.class);
    }
    private Bundle read() throws Exception {
        if(service==null)connect();
        Bundle b=(Bundle)get.invoke(service,PKG,0);
        return b==null ? new Bundle() : b;
    }
    void verifyAccess() throws Exception {
        read();
    }
    private boolean ownValue(Bundle p){
        return Arrays.equals(new String[]{SITE},p.getStringArray(KEY));
    }
    String apply(boolean block) throws Exception {
        java.io.File mark=Fileset.file("policy-owned");
        if(!block && !mark.exists())return "off";
        Bundle b=read();
        if(block){
            if(b.containsKey("URLAllowlist"))return "conflict";
            if(b.containsKey(KEY))return mark.exists() && ownValue(b) ? "set" : "conflict";
            if(!mark.exists() && !mark.createNewFile())throw new IOException("marker");
            b.putStringArray(KEY,new String[]{SITE});
            set.invoke(service,PKG,b,0);
            return ownValue(read())?"set":"error";
        }
        if(b.containsKey(KEY) && !ownValue(b))return "conflict";
        if(ownValue(b)){
            b.remove(KEY);set.invoke(service,PKG,b,0);
            if(read().containsKey(KEY))return "error";
        }
        if(mark.exists() && !mark.delete())throw new IOException("marker");
        return "off";
    }
}
