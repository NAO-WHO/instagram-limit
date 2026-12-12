package local.igquota.observer;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import java.io.IOException;
import java.io.OutputStream;

/** Saves the local event log on an explicit request from the module. */
public final class LogExport extends BroadcastReceiver {
    private static final String ACTION = "local.igquota.observer.EXPORT_LOG";
    private static final int MAX_BYTES = 70 * 1024;

    @Override public void onReceive(Context context, Intent intent) {
        if (!ACTION.equals(intent.getAction()) || !isOrderedBroadcast()) return;
        String fileName = intent.getStringExtra("file");
        String content = intent.getStringExtra("log");
        if (fileName == null || !fileName.matches("InstagramLimit-[0-9-]+\\.txt")
                || content == null || content.length() > ((MAX_BYTES + 2) / 3) * 4) {
            setResultCode(Activity.RESULT_CANCELED);
            return;
        }
        PendingResult result = goAsync();
        new Thread(() -> {
            try {
                byte[] bytes = Base64.decode(content, Base64.DEFAULT);
                if (bytes.length == 0 || bytes.length > MAX_BYTES) throw new IOException("Invalid log size");
                save(context.getContentResolver(), fileName, bytes);
                result.setResultCode(Activity.RESULT_OK);
            } catch (IOException | RuntimeException e) {
                result.setResultCode(Activity.RESULT_CANCELED);
            } finally {
                result.finish();
            }
        }, "igquota-log-export").start();
    }

    private static void save(ContentResolver resolver, String fileName, byte[] bytes) throws IOException {
        ContentValues metadata = new ContentValues();
        metadata.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
        metadata.put(MediaStore.Downloads.MIME_TYPE, "text/plain");
        metadata.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/");
        metadata.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri downloads = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        Uri file = resolver.insert(downloads, metadata);
        if (file == null) throw new IOException("Could not create log file");
        boolean saved = false;
        try {
            try (OutputStream out = resolver.openOutputStream(file)) {
                if (out == null) throw new IOException("Could not open log file");
                out.write(bytes);
            }
            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Downloads.IS_PENDING, 0);
            if (resolver.update(file, ready, null, null) != 1) throw new IOException("Could not publish log file");
            saved = true;
        } finally {
            if (!saved) resolver.delete(file, null, null);
        }
    }
}
