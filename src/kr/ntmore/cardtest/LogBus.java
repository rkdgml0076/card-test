package kr.ntmore.cardtest;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public final class LogBus {
    public interface Listener {
        void onLine(String line);
    }

    private static final ArrayList<String> LINES = new ArrayList<String>();
    private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);
    private static volatile Listener listener;

    private LogBus() {
    }

    public static void setListener(Listener value) {
        listener = value;
    }

    public static void add(Context context, String message) {
        final String line;
        final Listener current;
        synchronized (LINES) {
            line = TIME.format(new Date()) + "  " + message;
            LINES.add(line);
            if (LINES.size() > 200) {
                LINES.remove(0);
            }
            current = listener;
        }
        write(context, line);
        if (current != null) {
            current.onLine(line);
        }
    }

    public static String text() {
        synchronized (LINES) {
            if (LINES.isEmpty()) {
                return "아직 수신 없음.";
            }
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < LINES.size(); i++) {
                if (i > 0) {
                    out.append('\n');
                }
                out.append(LINES.get(i));
            }
            return out.toString();
        }
    }

    public static void clear(Context context) {
        synchronized (LINES) {
            LINES.clear();
        }
        File file = logFile(context);
        if (file.exists()) {
            file.delete();
        }
        Listener current = listener;
        if (current != null) {
            current.onLine("");
        }
    }

    private static void write(final Context context, final String line) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                FileOutputStream out = null;
                try {
                    out = new FileOutputStream(logFile(context), true);
                    out.write((line + "\n").getBytes("UTF-8"));
                } catch (IOException ignored) {
                } finally {
                    if (out != null) {
                        try {
                            out.close();
                        } catch (IOException ignored) {
                        }
                    }
                }
            }
        }).start();
    }

    private static File logFile(Context context) {
        return new File(context.getFilesDir(), "apdu-log.txt");
    }
}
