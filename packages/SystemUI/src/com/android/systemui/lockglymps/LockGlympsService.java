/*
 * Copyright (C) 2024-2025 Lunaris AOSP
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.systemui.lockglymps;

import android.app.Service;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.database.ContentObserver;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LockGlympsService extends Service {
    private static final String TAG = "LockGlympsService";
    private static final int MAX_CACHE_SIZE = 10;
    private static final int CONNECTION_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 15000;
    private static final int SCREEN_ON_DELAY = 800;
    private static final int SCREEN_OFF_DELAY = 450;
    
    private static final String LOCK_GLYMPS_ENABLED = "lock_glymps_enabled";
    private static final String LOCK_GLYMPS_SOURCE = "lock_glymps_source";
    private static final String LOCK_GLYMPS_WIFI_ONLY = "lock_glymps_wifi_only";
    private static final String LOCK_GLYMPS_CACHE_SIZE = "lock_glymps_cache_size";
    private static final String LOCK_GLYMPS_CUSTOM_URLS = "lock_glymps_custom_urls";
    private static final String LOCK_GLYMPS_CHANGE_ON = "lock_glymps_change_on";
    private static final String LOCK_GLYMPS_TIMER_INTERVAL = "lock_glymps_timer_interval";
    private static final String LOCK_GLYMPS_WALLPAPER_TARGET = "lock_glymps_wallpaper_target";
    
    private static final String STORAGE_FOLDER = "Glymps";
    
    private static final int TARGET_LOCK_SCREEN = 0;
    private static final int TARGET_HOME_SCREEN = 1;
    private static final int TARGET_BOTH = 2;

    private static final int CHANGE_ON_TIMER = 2;
    private static final long MIN_TIMER_INTERVAL = 60_000L;

    private static final String[] SETTINGS = {
            LOCK_GLYMPS_ENABLED, LOCK_GLYMPS_SOURCE, LOCK_GLYMPS_WIFI_ONLY,
            LOCK_GLYMPS_CACHE_SIZE, LOCK_GLYMPS_CUSTOM_URLS, LOCK_GLYMPS_CHANGE_ON,
            LOCK_GLYMPS_TIMER_INTERVAL, LOCK_GLYMPS_WALLPAPER_TARGET,
    };
    
    private WallpaperManager mWallpaperManager;
    private ExecutorService mExecutor;
    private Handler mHandler;
    private File mCacheDir;
    private Random mRandom;
    private ScreenStateReceiver mScreenReceiver;
    private PowerManager.WakeLock mWakeLock;
    private Runnable mTimerRunnable;
    
    // Written on the main thread, read by the executor too
    private volatile boolean mEnabled = false;
    private volatile int mWallpaperSource = 0;
    private volatile boolean mWifiOnly = true;
    private volatile int mCacheSize = 5;
    private int mChangeOn = 1;
    private long mTimerInterval = 1800000; // 30 minutes default
    private volatile int mWallpaperTarget = TARGET_LOCK_SCREEN;
    private volatile List<String> mCustomUrls = new ArrayList<>();
    private volatile boolean mDestroyed = false;

    private ContentObserver mSettingsObserver;
    
    private int mCurrentIndex = 0;
    private Runnable mPendingWallpaperChange = null;
    
    @Override
    public void onCreate() {
        super.onCreate();
        
        mWallpaperManager = WallpaperManager.getInstance(this);
        mExecutor = Executors.newSingleThreadExecutor();
        mHandler = new Handler(Looper.getMainLooper());
        mRandom = new Random();
        
        mCacheDir = new File(getCacheDir(), "lock_glymps");
        if (!mCacheDir.exists()) {
            mCacheDir.mkdirs();
        }
        
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG + ":WallpaperChange");
        }
        
        // The settings app starts this before it has stored the switch, so follow the settings
        // instead of trusting what the intents find.
        mSettingsObserver = new ContentObserver(mHandler) {
            @Override
            public void onChange(boolean selfChange) {
                refreshSettings();
                if (!mEnabled) stopSelf();
            }
        };
        for (String key : SETTINGS) {
            getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(key), false, mSettingsObserver);
        }

        loadSettings();
        registerScreenReceiver();
        
        if (mEnabled) {
            mExecutor.execute(this::preFetchWallpapers);
            
            if (mChangeOn == 2) {
                startTimer();
            }
        }
    }
    
    private void registerScreenReceiver() {
        if (mScreenReceiver != null) {
            try {
                unregisterReceiver(mScreenReceiver);
            } catch (Exception e) {
            }
            mScreenReceiver = null;
        }
        
        if (mChangeOn == 0 || mChangeOn == 1) {
            mScreenReceiver = new ScreenStateReceiver();
            IntentFilter filter = new IntentFilter();
            
            if (mChangeOn == 0) {
                filter.addAction(Intent.ACTION_SCREEN_ON);
                filter.addAction(Intent.ACTION_USER_PRESENT);
            } else {
                filter.addAction(Intent.ACTION_SCREEN_OFF);
            }
            
            registerReceiver(mScreenReceiver, filter);
            Log.d(TAG, "Screen receiver registered for: " + (mChangeOn == 0 ? "SCREEN_ON" : "SCREEN_OFF"));
        }
    }
    
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if ("REFRESH_SETTINGS".equals(action)) {
                refreshSettings();
            } else if ("CLEAR_CACHE".equals(action)) {
                mExecutor.execute(this::clearCache);
            } else if ("APPLY_NOW".equals(action)) {
                Log.d(TAG, "Manual wallpaper change requested");
                if (mEnabled && mExecutor != null && !mExecutor.isShutdown()) {
                    mExecutor.execute(this::changeWallpaper);
                } else {
                    Log.w(TAG, "Cannot apply wallpaper: feature disabled or executor unavailable");
                }
            }
        }
        return START_STICKY;
    }
    
    private void refreshSettings() {
        if (mDestroyed) return;
        final int oldChangeOn = mChangeOn;
        final long oldInterval = mTimerInterval;
        final int oldSource = mWallpaperSource;
        final List<String> oldUrls = mCustomUrls;
        loadSettings();

        if (oldChangeOn != mChangeOn) {
            registerScreenReceiver();
        }

        if (!mEnabled || mChangeOn != CHANGE_ON_TIMER) {
            stopTimer();
        } else if (mTimerRunnable == null || oldInterval != mTimerInterval) {
            startTimer();
        }

        // What was downloaded from the old source would still be shown first
        if (oldSource != mWallpaperSource
                || (mWallpaperSource == 1 && !oldUrls.equals(mCustomUrls))) {
            mExecutor.execute(this::clearCache);
        }
        if (mEnabled) {
            mExecutor.execute(this::preFetchWallpapers);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mDestroyed = true;
        getContentResolver().unregisterContentObserver(mSettingsObserver);
        stopTimer();
        
        if (mScreenReceiver != null) {
            try {
                unregisterReceiver(mScreenReceiver);
            } catch (Exception e) {
                Log.e(TAG, "Error unregistering receiver", e);
            }
            mScreenReceiver = null;
        }
        
        if (mPendingWallpaperChange != null) {
            mHandler.removeCallbacks(mPendingWallpaperChange);
            mPendingWallpaperChange = null;
        }
        
        if (mExecutor != null) {
            mExecutor.shutdownNow();
            mExecutor = null;
        }
        
        if (mWakeLock != null) {
            if (mWakeLock.isHeld()) {
                mWakeLock.release();
            }
            mWakeLock = null;
        }
        // The executor can still be in a download, so the rest stays for it
    }
    
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
    
    private void loadSettings() {
        try {
            mEnabled = Settings.System.getInt(getContentResolver(), LOCK_GLYMPS_ENABLED, 0) == 1;
            mWallpaperSource = Settings.System.getInt(getContentResolver(), LOCK_GLYMPS_SOURCE, 0);
            mWifiOnly = Settings.System.getInt(getContentResolver(), LOCK_GLYMPS_WIFI_ONLY, 1) == 1;
            mCacheSize = Settings.System.getInt(getContentResolver(), LOCK_GLYMPS_CACHE_SIZE, 5);
            mChangeOn = Settings.System.getInt(getContentResolver(), LOCK_GLYMPS_CHANGE_ON, 1);
            mTimerInterval = Settings.System.getLong(getContentResolver(), LOCK_GLYMPS_TIMER_INTERVAL, 1800000L);
            mTimerInterval = Math.max(mTimerInterval, MIN_TIMER_INTERVAL);
            mWallpaperTarget = Settings.System.getInt(getContentResolver(), LOCK_GLYMPS_WALLPAPER_TARGET, TARGET_LOCK_SCREEN);
            
            String urls = Settings.System.getString(getContentResolver(), LOCK_GLYMPS_CUSTOM_URLS);
            List<String> customUrls = new ArrayList<>();
            if (urls != null && !urls.isEmpty()) {
                String[] urlArray = urls.split(",");
                for (String url : urlArray) {
                    String trimmed = url.trim();
                    if (!trimmed.isEmpty()) {
                        customUrls.add(trimmed);
                    }
                }
            }
            mCustomUrls = customUrls;
            
            String targetStr = mWallpaperTarget == TARGET_LOCK_SCREEN ? "lock screen" : 
                              mWallpaperTarget == TARGET_HOME_SCREEN ? "home screen" : "both";
            
            Log.d(TAG, "Settings loaded - Enabled: " + mEnabled + ", Source: " + mWallpaperSource + 
                ", ChangeOn: " + (mChangeOn == 0 ? "screen-on" : mChangeOn == 1 ? "screen-off" : "timer") +
                ", TimerInterval: " + mTimerInterval + "ms" + ", Target: " + targetStr);
        } catch (Exception e) {
            Log.e(TAG, "Error loading settings", e);
        }
    }
    
    private void startTimer() {
        if (mHandler == null || mTimerInterval <= 0) return;
        
        stopTimer();
        
        mTimerRunnable = new Runnable() {
            @Override
            public void run() {
                if (mExecutor != null && !mExecutor.isShutdown()) {
                    mExecutor.execute(() -> changeWallpaper());
                }
                
                if (mHandler != null && mTimerRunnable != null) {
                    mHandler.postDelayed(mTimerRunnable, mTimerInterval);
                }
            }
        };
        
        mHandler.postDelayed(mTimerRunnable, mTimerInterval);
        Log.d(TAG, "Timer started with interval: " + mTimerInterval + "ms");
    }
    
    private void stopTimer() {
        if (mHandler != null && mTimerRunnable != null) {
            mHandler.removeCallbacks(mTimerRunnable);
            mTimerRunnable = null;
            Log.d(TAG, "Timer stopped");
        }
    }
    
    private boolean shouldDownload() {
        if (!mWifiOnly) return true;
        
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        
        NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
        return activeNetwork != null && 
               activeNetwork.isConnected() && 
               activeNetwork.getType() == ConnectivityManager.TYPE_WIFI;
    }
    
    private void preFetchWallpapers() {
        if (mWallpaperSource == 2) {
            Log.d(TAG, "Using local folder source, skipping cache");
            return;
        }
        
        if (!shouldDownload()) {
            Log.d(TAG, "WiFi not available, skipping pre-fetch");
            return;
        }
        
        File[] cachedFiles = mCacheDir.listFiles();
        int currentCacheCount = cachedFiles != null ? cachedFiles.length : 0;
        
        Log.d(TAG, "Current cache: " + currentCacheCount + ", Target: " + mCacheSize);
        
        while (mEnabled && !mDestroyed && currentCacheCount < Math.min(mCacheSize, MAX_CACHE_SIZE)) {
            Bitmap wallpaper = downloadWallpaper();
            if (wallpaper == null) break;
            File cacheFile = new File(mCacheDir, "wallpaper_" + System.currentTimeMillis() + ".png");
            boolean saved = !mDestroyed && saveBitmapToFile(wallpaper, cacheFile);
            wallpaper.recycle();
            // Would download for ever if nothing can be stored
            if (!saved) break;
            currentCacheCount++;
            Log.d(TAG, "Cached wallpaper: " + cacheFile.getName());
        }
        
        cleanOldCache();
    }
    
    private Bitmap downloadWallpaper() {
        String url = mDestroyed ? null : getWallpaperUrl();
        if (url == null) {
            Log.w(TAG, "No URL available");
            return null;
        }
        
        HttpURLConnection connection = null;
        InputStream input = null;
        
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setDoInput(true);
            connection.setConnectTimeout(CONNECTION_TIMEOUT);
            connection.setReadTimeout(READ_TIMEOUT);
            connection.setRequestProperty("User-Agent", "LockGlymps/1.0");
            connection.connect();
            
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.e(TAG, "HTTP error code: " + responseCode);
                return null;
            }
            
            input = connection.getInputStream();
            Bitmap bitmap = BitmapFactory.decodeStream(input);
            
            if (bitmap != null) {
                Log.d(TAG, "Downloaded bitmap: " + bitmap.getWidth() + "x" + bitmap.getHeight());
            }
            
            return bitmap;
        } catch (Exception e) {
            Log.e(TAG, "Error downloading wallpaper", e);
            return null;
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (IOException e) {
                    Log.e(TAG, "Error closing input stream", e);
                }
            }
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
    
    private String getWallpaperUrl() {
        switch (mWallpaperSource) {
            case 0:
                return "https://picsum.photos/1080/1920";
                
            case 1:
                final List<String> customUrls = mCustomUrls;
                if (customUrls.isEmpty()) {
                    Log.w(TAG, "Custom URLs list is empty");
                    return null;
                }
                return customUrls.get(mRandom.nextInt(customUrls.size()));
                
            case 2:
                return null;
                
            default:
                return "https://picsum.photos/1080/1920";
        }
    }
    
    private File getLocalWallpaper() {
        File storageDir = new File(Environment.getExternalStorageDirectory(), STORAGE_FOLDER);
        
        if (!storageDir.exists() || !storageDir.isDirectory()) {
            Log.w(TAG, "Local folder doesn't exist: " + storageDir.getPath());
            return null;
        }
        
        File[] files = storageDir.listFiles((dir, name) -> {
            String lower = name.toLowerCase();
            return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || 
                   lower.endsWith(".png") || lower.endsWith(".webp");
        });
        
        if (files == null || files.length == 0) {
            Log.w(TAG, "No wallpapers found in: " + storageDir.getPath());
            return null;
        }
        
        return files[mRandom.nextInt(files.length)];
    }
    
    private boolean saveBitmapToFile(Bitmap bitmap, File file) {
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.PNG, 90, fos);
            fos.flush();
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Error saving bitmap to file", e);
            return false;
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException e) {
                    Log.e(TAG, "Error closing file output stream", e);
                }
            }
        }
    }
    
    private void scheduleWallpaperChange() {
        if (!mEnabled) {
            Log.d(TAG, "Feature disabled");
            return;
        }
        
        if (mPendingWallpaperChange != null) {
            mHandler.removeCallbacks(mPendingWallpaperChange);
        }
        
        final int delay = mChangeOn == 0 ? SCREEN_ON_DELAY : SCREEN_OFF_DELAY;
        
        mPendingWallpaperChange = () -> {
            if (mExecutor != null && !mExecutor.isShutdown()) {
                mExecutor.execute(this::changeWallpaper);
            }
            mPendingWallpaperChange = null;
        };
        
        mHandler.postDelayed(mPendingWallpaperChange, delay);
        Log.d(TAG, "Wallpaper change scheduled in " + delay + "ms");
    }
    
    private void changeWallpaper() {
        if (!mEnabled) {
            Log.d(TAG, "Feature disabled");
            return;
        }
        
        if (mWakeLock != null && !mWakeLock.isHeld()) {
            try {
                mWakeLock.acquire(10000);
            } catch (Exception e) {
                Log.e(TAG, "Failed to acquire wake lock", e);
            }
        }
        
        Bitmap bitmap = null;
        
        try {
            if (mWallpaperSource == 2) {
                File localFile = getLocalWallpaper();
                if (localFile != null) {
                    bitmap = BitmapFactory.decodeFile(localFile.getPath());
                    if (bitmap != null) {
                        Log.d(TAG, "Loaded wallpaper from local folder: " + localFile.getName());
                    }
                }
            } 
            else {
                File[] cachedFiles = mCacheDir != null ? mCacheDir.listFiles() : null;
                if (cachedFiles == null || cachedFiles.length == 0) {
                    Log.w(TAG, "No cached wallpapers available");
                    if (shouldDownload()) {
                        bitmap = downloadWallpaper();
                    }
                } else {
                    if (mCurrentIndex >= cachedFiles.length) {
                        mCurrentIndex = 0;
                    }
                    File wallpaperFile = cachedFiles[mCurrentIndex];
                    mCurrentIndex++;
                    
                    bitmap = BitmapFactory.decodeFile(wallpaperFile.getPath());
                    if (bitmap != null) {
                        wallpaperFile.delete();
                        if (mExecutor != null && !mExecutor.isShutdown()) {
                            mExecutor.execute(this::preFetchWallpapers);
                        }
                    } else {
                        Log.e(TAG, "Failed to decode cached wallpaper");
                    }
                }
            }
            
            if (bitmap != null) {
                setWallpaperFromBitmap(bitmap);
            } else {
                Log.w(TAG, "No bitmap available to set");
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Error changing wallpaper", e);
        } finally {
            if (bitmap != null) {
                bitmap.recycle();
            }
            
            if (mWakeLock != null && mWakeLock.isHeld()) {
                try {
                    mWakeLock.release();
                } catch (Exception e) {
                    Log.e(TAG, "Failed to release wake lock", e);
                }
            }
        }
    }
    
    private void setWallpaperFromBitmap(Bitmap bitmap) {
        if (mWallpaperManager == null) {
            Log.e(TAG, "WallpaperManager is null");
            return;
        }
        
        try {
            int flags = getWallpaperFlags();
            
            int wallpaperId = mWallpaperManager.setBitmap(
                bitmap,
                null,
                false,
                flags
            );
            
            String targetStr = mWallpaperTarget == TARGET_LOCK_SCREEN ? "lock screen" : 
                              mWallpaperTarget == TARGET_HOME_SCREEN ? "home screen" : "both";
            
            Log.d(TAG, "Wallpaper changed successfully for " + targetStr + ", ID: " + wallpaperId);
            
        } catch (IOException e) {
            Log.e(TAG, "Error setting wallpaper", e);
        }
    }
    
    private int getWallpaperFlags() {
        switch (mWallpaperTarget) {
            case TARGET_LOCK_SCREEN:
                return WallpaperManager.FLAG_LOCK;
            case TARGET_HOME_SCREEN:
                return WallpaperManager.FLAG_SYSTEM;
            case TARGET_BOTH:
                return WallpaperManager.FLAG_LOCK | WallpaperManager.FLAG_SYSTEM;
            default:
                return WallpaperManager.FLAG_LOCK;
        }
    }
    
    private void cleanOldCache() {
        if (mCacheDir == null) return;
        
        File[] cachedFiles = mCacheDir.listFiles();
        int limit = Math.max(1, Math.min(mCacheSize, MAX_CACHE_SIZE));
        if (cachedFiles == null || cachedFiles.length <= limit) {
            return;
        }
        
        java.util.Arrays.sort(cachedFiles, (f1, f2) -> 
            Long.compare(f1.lastModified(), f2.lastModified()));
        
        int toDelete = cachedFiles.length - limit;
        for (int i = 0; i < toDelete; i++) {
            if (cachedFiles[i].delete()) {
                Log.d(TAG, "Deleted old cache: " + cachedFiles[i].getName());
            }
        }
    }
    
    private void clearCache() {
        if (mCacheDir == null) return;
        
        File[] cachedFiles = mCacheDir.listFiles();
        if (cachedFiles != null) {
            for (File file : cachedFiles) {
                file.delete();
            }
        }
        mCurrentIndex = 0;
        Log.d(TAG, "Cache cleared");
    }
    
    private class ScreenStateReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            
            String action = intent.getAction();
            
            if (Intent.ACTION_SCREEN_ON.equals(action) && mChangeOn == 0) {
                Log.d(TAG, "Screen turned on, scheduling wallpaper change");
                scheduleWallpaperChange();
            } else if (Intent.ACTION_SCREEN_OFF.equals(action) && mChangeOn == 1) {
                Log.d(TAG, "Screen turned off, scheduling wallpaper change");
                scheduleWallpaperChange();
            } else if (Intent.ACTION_USER_PRESENT.equals(action) && mChangeOn == 0) {
                if (mPendingWallpaperChange != null) {
                    Log.d(TAG, "Device unlocked, cancelling pending wallpaper change");
                    mHandler.removeCallbacks(mPendingWallpaperChange);
                    mPendingWallpaperChange = null;
                }
            }
        }
    }
}
