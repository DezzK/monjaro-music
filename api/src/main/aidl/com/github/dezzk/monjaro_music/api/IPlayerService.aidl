package com.github.dezzk.monjaro_music.api;

import com.github.dezzk.monjaro_music.api.IPlayerListener;
import com.github.dezzk.monjaro_music.api.PathList;

/** Player.kt between two apps. New methods go to the end. */
oneway interface IPlayerService {
    void addListener(IPlayerListener listener);
    void removeListener(IPlayerListener listener);
    void play();
    void pause();
    void next();
    void previous();
    void skipForward();
    void skipBack();
    void seekTo(long position);
    void playFolderFrom(String path);
    void playFromQueue(String path);
    void playTracks(in PathList paths);
    void enqueue(in PathList paths);
    void removeFromQueue(in PathList paths);
    void clearQueue();
    void toggleShuffle();
    void cycleRepeat();
    void setSpeed(float speed);
    void setSkipSeconds(int seconds);
    void startSleepTimer(int minutes);
    void cancelSleepTimer();
    void returnFromRadio();
    void openRadio();
}
