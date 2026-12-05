package android.os;
import java.util.HashMap;
public class Bundle{
    public final HashMap<String,Object> fields=new HashMap<>();
    public Bundle(){}
    public Bundle(Bundle other){fields.putAll(other.fields);}
    public boolean containsKey(String k){return fields.containsKey(k);}
    public String[] getStringArray(String k){Object v=fields.get(k);return v instanceof String[]?(String[])v:null;}
    public void putStringArray(String k,String[] a){fields.put(k,a);}
    public void remove(String k){fields.remove(k);}
}
