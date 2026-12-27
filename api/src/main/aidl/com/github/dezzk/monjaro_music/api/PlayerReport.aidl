package com.github.dezzk.monjaro_music.api;

/** What is left of PlayerState without the track and the queue. New fields go to the end. */
parcelable PlayerReport {
    boolean playing;
    long position;
    float speed;
    int skipSeconds;
    /** 0 while the sleep timer is off. */
    int sleepMinutes;
    long sleepMillisLeft;
    boolean radioShown;
}
