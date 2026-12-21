package com.ultrasshservice.util;

import android.content.Context;
import android.os.Build;

import androidx.annotation.RequiresApi;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;


public class FileUtils {

    public static String readFromRaw(Context context, int resId) {
        InputStream in = context.getResources().openRawResource(resId);
        Scanner scanner = new Scanner(in, "UTF-8").useDelimiter("\\A"); // String, não Charset
        StringBuilder sb = new StringBuilder();
        while (scanner.hasNext()) {
            sb.append(scanner.next());
        }
        scanner.close();
        return sb.toString();
    }

    public static void saveTextFile(File file, String contents) {
        try {

            if (!file.exists()) {
                file.createNewFile();
            }

            FileWriter writer = new FileWriter(file, false);
            writer.write(contents);

            writer.close();

        } catch (IOException e) {
            //	Log.d(TAG, "error writing file: " + path, e);
            e.printStackTrace();
        }
    }
}
