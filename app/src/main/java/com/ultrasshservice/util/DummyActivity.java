package com.ultrasshservice.util;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/*
 * To combat background service being stopped/swiped
 */
public class DummyActivity extends AppCompatActivity {
    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        finish();
    }
}
