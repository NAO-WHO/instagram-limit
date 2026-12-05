package local.igquota.root;
import android.os.IUserManager;
public class PolicyTest{
   static void check(boolean yes){if(!yes)throw new AssertionError();}
   public static void main(String[] args)throws Exception{
       Policy p=new Policy();IUserManager.Stub s=IUserManager.Stub.binder;
       s.data.fields.put("OtherKey",true);
       check(p.apply(true).equals("set"));check(p.apply(true).equals("set"));
       check(s.data.getStringArray("URLBlocklist")[0].equals("instagram.com"));
       check(Boolean.TRUE.equals(s.data.fields.get("OtherKey")));
       check(new Policy().apply(false).equals("off"));check(!s.data.containsKey("URLBlocklist"));
       s.data.putStringArray("URLBlocklist",new String[]{"other.example"});
       check(p.apply(true).equals("conflict"));check(p.apply(false).equals("off"));check(s.data.containsKey("URLBlocklist"));
       s.data.remove("URLBlocklist");s.data.putStringArray("URLAllowlist",new String[]{"*.example"});
       check(p.apply(true).equals("conflict"));check(!s.data.containsKey("URLBlocklist"));
       s.data.remove("URLAllowlist");s.reject=true;
       try{p.apply(true);throw new AssertionError();}catch(java.lang.reflect.InvocationTargetException expected){}
       s.reject=false;check(p.apply(false).equals("off"));
       check(p.apply(true).equals("set"));s.data.putStringArray("URLBlocklist",new String[]{"changed.example"});
       check(p.apply(false).equals("conflict"));check(s.data.getStringArray("URLBlocklist")[0].equals("changed.example"));
       System.out.println("Policy simulation passed: target, existing restrictions, conflict, failed write, cleanup.");
   }
}
