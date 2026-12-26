package com.github.dezzk.monjaro_music.api;

/** Track between two apps. New fields go to the end. */
parcelable TrackReport {
    String path;
    String title;
    String artist;
    String album;
    long duration;
    long[] chapterStarts;
    String[] chapterTitles;
}
