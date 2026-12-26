package com.github.dezzk.monjaro_music.api;

import com.github.dezzk.monjaro_music.api.IRadioListener;
import com.github.dezzk.monjaro_music.api.RadioStation;

/** RadioTuner.kt between two apps. New methods go to the end. */
oneway interface IRadioService {
    void addListener(IRadioListener listener);
    void removeListener(IRadioListener listener);
    void connect();
    void reconnect();
    void play();
    void pause();
    void seek(boolean up);
    void step(boolean up);
    /** A RadioBand's name. */
    void switchBand(String band);
    void tune(in RadioStation station);
    void refreshStations();
    void stopScan();
    void toggleFavorite(in RadioStation station);
    void cancelAnnouncement();
}
