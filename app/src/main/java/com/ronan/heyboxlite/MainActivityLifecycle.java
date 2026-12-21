package com.ronan.heyboxlite;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;

/** Owns Activity foreground/background transitions and resource cleanup. */
final class MainActivityLifecycle {
    private static final long PRESENCE_INTERVAL_MS = 600_000L;

    private final MainActivity activity;
    private boolean watchingReading;
    private final BroadcastReceiver readingEvents = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (!activity.activityResumed || activity.readingTimeTracker == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                activity.readingTimeTracker.setInteractive(false);
                return;
            }
            if (Intent.ACTION_TIMEZONE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)) {
                activity.readingTimeTracker.pause();
            }
            refreshReading();
        }
    };

    private void watchReading() {
        if (watchingReading || activity.readingTimeTracker == null) return;
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        // Only protected system actions. Use the system-only overload on API 21 and later.
        activity.registerReceiver(readingEvents, filter);
        watchingReading = true;
    }

    private void stopWatchingReading() {
        if (!watchingReading) return;
        activity.unregisterReceiver(readingEvents);
        watchingReading = false;
    }

    private void refreshReading() {
        if (activity.readingTimeTracker == null || activity.accountBlockedScreen) return;
        PowerManager power = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
        KeyguardManager lock = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
        boolean interactive = (power == null || power.isInteractive()) && (lock == null || !lock.isKeyguardLocked());
        activity.readingTimeTracker.setInteractive(interactive);
        if (interactive) {
            resumeReading();
            if (activity.composeAppHost != null) activity.composeAppHost.refreshReadingIfVisible();
        }
    }

    private final Runnable presenceTick = new Runnable() {
        @Override
        public void run() {
            PresenceReporter.ping(activity.session, activity.readingTimeTracker,
                    activity::applyAccessStatus);
            activity.handler.postDelayed(this, PRESENCE_INTERVAL_MS);
        }
    };

    MainActivityLifecycle(MainActivity activity) {
        this.activity = activity;
    }

    void onResume() {
        activity.activityResumed = true;
        if (activity.checkinCenterPage != null && "checkin_center".equals(activity.screen)) {
            activity.checkinCenterPage.onResume();
        }
        if (activity.checkinLeaderboardController != null
                && "leaderboard".equals(activity.screen)) {
            activity.checkinLeaderboardController.onResume();
        }
        if ("login".equals(activity.screen) && activity.qrLoginPage != null) {
            activity.qrLoginPage.resume();
        }
        if (activity.accountBlockedScreen) {
            PresenceReporter.pingNow(activity.session, activity.readingTimeTracker,
                    activity::applyAccessStatus);
            return;
        }
        watchReading();
        refreshReading();
        PresenceReporter.ping(activity.session, activity.readingTimeTracker,
                activity::applyAccessStatus);
        activity.handler.removeCallbacks(presenceTick);
        activity.handler.postDelayed(presenceTick, PRESENCE_INTERVAL_MS);
    }

    void onPause() {
        activity.activityResumed = false;
        stopWatchingReading();
        if (activity.crownInput != null) activity.crownInput.cancel();
        if (activity.checkinCenterPage != null) activity.checkinCenterPage.onPause();
        if (activity.checkinLeaderboardController != null) {
            activity.checkinLeaderboardController.onPause();
        }
        if (activity.qrLoginPage != null) activity.qrLoginPage.pause();
        if (activity.readingTimeTracker != null) activity.readingTimeTracker.pause();
        activity.handler.removeCallbacks(presenceTick);
        activity.saveCurrentDetailProgress();
    }

    private void resumeReading() {
        if (!"detail".equals(activity.screen) || activity.readingTimeTracker == null) return;
        ComposeDetailContext detail = activity.composeDetailContext();
        FeedItem item = detail == null ? activity.nativeDetail.item : detail.getItem();
        boolean loaded = detail == null ? activity.nativeDetail.body != null : detail.getBody() != null;
        if (item == null || !loaded) return;
        activity.readingTimeTracker.start(item.article, item.id);
        activity.readingTimeTracker.tagTopic(item.topicName);
    }

    void onTrimMemory(int level) {
        CrashBreadcrumbs.record("memory trim level=" + level);
        if (level < ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) return;
        clearVisualResources();
    }

    void onLowMemory() {
        clearVisualResources();
    }

    void onDestroy() {
        stopWatchingReading();
        activity.saveCurrentDetailProgress();
        if (activity.composeBridge != null) activity.composeBridge.close();
        if (activity.composeAppHost != null) activity.composeAppHost.close();
        if (activity.crownInput != null) activity.crownInput.cancel();
        if (activity.readingTimeTracker != null) activity.readingTimeTracker.pause();
        if (activity.checkinCenterPage != null) {
            activity.checkinCenterPage.close();
            activity.checkinCenterPage = null;
        }
        if (activity.checkinLeaderboardController != null) {
            activity.checkinLeaderboardController.close();
            activity.checkinLeaderboardController = null;
        }
        if (activity.checkinCenterCoordinator != null) {
            activity.checkinCenterCoordinator.close();
            activity.checkinCenterCoordinator = null;
        }
        activity.stopQrPolling();
        if (activity.qrLoginPage != null) {
            activity.qrLoginPage.close();
            activity.qrLoginPage = null;
        }
        activity.pageTransitions.cancelNow();
        activity.detailNavigation.reset();
        if (activity.feedPage != null) activity.feedPage.close();
        if (activity.savedContentController != null) activity.savedContentController.close();
        activity.nativeDetail.close();
        if (activity.content instanceof BackSwipeFrameLayout) {
            ((BackSwipeFrameLayout) activity.content).cancelMotion();
        }
        ImageLoader.cancelTree(activity.content);
        activity.screenSnapshots.releaseAll();
        activity.fullScreenSnapshots.releaseAll();
        activity.retainedPages.clear();
        if (activity.searchPage != null) activity.searchPage.close();
        if (activity.searchBars != null) activity.searchBars.clear();
        if (activity.writeActions != null) activity.writeActions.close();
        activity.handler.removeCallbacksAndMessages(null);
        if (activity.writeTokenProvider != null) activity.writeTokenProvider.close();
        if (activity.api != null) activity.api.close();
        if (activity.cacheMaintenance != null) activity.cacheMaintenance.close();
        if (activity.diagnosticsController != null) activity.diagnosticsController.close();
    }

    private void clearVisualResources() {
        ImageLoader.clear();
        activity.screenSnapshots.clear();
        activity.fullScreenSnapshots.clear();
    }
}
