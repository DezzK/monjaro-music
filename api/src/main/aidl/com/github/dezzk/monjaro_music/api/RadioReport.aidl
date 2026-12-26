package com.github.dezzk.monjaro_music.api;

import com.github.dezzk.monjaro_music.api.RadioStation;

/** RadioState between two apps. New fields go to the end. */
parcelable RadioReport {
    /** A RadioState.Connection's name. */
    String connection;
    @nullable RadioStation station;
    boolean playing;
    boolean scanning;
    boolean refreshing;
    List<RadioStation> stations;
    List<RadioStation> favorites;
    @nullable String announcement;
    /** 0 when no seek runs: no band starts there. */
    int seekFrom;
    /** 1 up the band, -1 down, 0 when nobody can say. */
    int seekWay;
}
