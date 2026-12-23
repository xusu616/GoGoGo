package com.suku616miao.meow.miaowuwu;

import android.content.Context;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;

public class BaseActivity extends AppCompatActivity {
    @Override
    protected void attachBaseContext(Context newBase) {
        getDelegate().setLocalNightMode(com.suku616miao.meow.miaowuwu.ui.UiPreferences.nightMode(newBase));
        super.attachBaseContext(newBase);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        com.suku616miao.meow.miaowuwu.ui.UiPreferences.applyTheme(this);
        super.onCreate(savedInstanceState);
    }
}
