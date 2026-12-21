package com.ultrasshservice;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Reporta erros
 *
 * @author dFiR30n
 */
public class TopExceptionHandler implements Thread.UncaughtExceptionHandler {
    private static final String FILE_ERROR = "stack.trace";
    private static TopExceptionHandler mExceptionHandler;
    private final Thread.UncaughtExceptionHandler defaultUEH;
    private final Context mContext;
    private final File mFileTemp;

    // inicia
    public static void init(Context context) {
        if (mExceptionHandler == null) {
            mExceptionHandler = new TopExceptionHandler(context);
        }
        Thread.setDefaultUncaughtExceptionHandler(mExceptionHandler);
    }

    private TopExceptionHandler(Context context) {
        this.defaultUEH = Thread.getDefaultUncaughtExceptionHandler();
        this.mContext = context;
        this.mFileTemp = new File(mContext.getFilesDir(), FILE_ERROR);
    }

    public void uncaughtException(Thread t, Throwable e) {
        StackTraceElement[] arr = e.getStackTrace();

        StringBuilder report = new StringBuilder(e + "\n\n");
        report.append("--------- Stack trace ---------\n\n");
        for (StackTraceElement stackTraceElement : arr) {
            report.append("    ").append(stackTraceElement.toString()).append("\n");
        }
        report.append("-------------------------------\n\n");

        // If the exception was thrown in a background thread inside
        // AsyncTask, then the actual exception can be found with getCause
        report.append("--------- Cause ---------\n\n");
        Throwable cause = e.getCause();
        if (cause != null) {
            report.append(cause).append("\n\n");
            arr = cause.getStackTrace();
            for (StackTraceElement stackTraceElement : arr) {
                report.append("    ").append(stackTraceElement.toString()).append("\n");
            }
        }
        report.append("-------------------------------\n\n");

        // salva logs
        writeToFileLog(report.toString(), mContext);

        defaultUEH.uncaughtException(t, e);
    }

    private void writeToFileLog(String logError, Context context) {

        // salva log em armazenamento externo
		/*File dir = new File(context.getExternalFilesDir("erros"),
			"Android/data/" + context.getPackageName() + "/files");
		
		if (!dir.exists()) {
			dir.mkdir();
		}*/

        // salva log se possível
        //if (dir.canWrite()) {
        File logFile = new File(context.getExternalFilesDir("erros"), "SocksHttpLogError.txt");
        writeToFile(logError, logFile);
        //}

        // salva log temporario
        writeToFile(logError, mFileTemp);
    }

    private void writeToFile(String txt, File file) {
        // cria arquivo se não existir
        if (!file.exists()) {
            try {
                file.createNewFile();
            } catch (IOException error) {
                // ..
            }
        }
        // sobrescreve o log
        try {
            FileOutputStream trace = new FileOutputStream(file);
            trace.write(txt.getBytes());
            trace.close();
        } catch (IOException ioe) {
            // ..
        }
    }
}
