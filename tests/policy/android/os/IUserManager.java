package android.os;
public interface IUserManager extends IBinder{
    Bundle getApplicationRestrictionsForUser(String name,int user);
    void setApplicationRestrictions(String name,Bundle b,int user);
    public class Stub implements IUserManager{
        public static final Stub binder=new Stub();
        public Bundle data=new Bundle(); public boolean reject;
        public static IUserManager asInterface(IBinder b){return (IUserManager)b;}
        public Bundle getApplicationRestrictionsForUser(String n,int u){if(!n.equals("com.android.chrome")||u!=0)throw new AssertionError();return new Bundle(data);}
        public void setApplicationRestrictions(String n,Bundle b,int u){if(reject)throw new IllegalStateException();data=new Bundle(b);}
    }
}
