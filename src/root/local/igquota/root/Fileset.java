package local.igquota.root;
import android.util.AtomicFile;
import java.io.*;
import java.util.Properties;

final class Fileset {
    static final File DIR=new File("/data/adb/igquota_state");
    static final File MOD=new File("/data/adb/modules/igquota");
    static File file(String name){return new File(DIR,name);}
    static Properties read(String name) throws IOException {
        Properties p=new Properties();
        AtomicFile a=new AtomicFile(file(name));
        if(!file(name).exists() && !file(name+".bak").exists())return p;
        try(InputStream f=a.openRead()){p.load(f);}
        return p;
    }
    static void save(String name,Properties p) throws IOException {
        AtomicFile a=new AtomicFile(file(name)); FileOutputStream out=a.startWrite();
        try{p.store(out,null);a.finishWrite(out);}catch(IOException e){a.failWrite(out);throw e;}
    }
    static void log(String message) {
        File f=file("events.log");
        if(f.length()>32768) f.renameTo(file("events.old"));
        try(FileWriter w=new FileWriter(f,true)){w.write(java.time.Instant.now()+" "+message+"\n");}catch(IOException ignored){}
    }
}
