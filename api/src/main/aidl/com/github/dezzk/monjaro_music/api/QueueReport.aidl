package com.github.dezzk.monjaro_music.api;

import com.github.dezzk.monjaro_music.api.PathList;

/** PlayQueueState between two apps. New fields go to the end. */
parcelable QueueReport {
    PathList tracks;
    int index;
    boolean shuffle;
    /** A RepeatMode's name. */
    String repeat;
    /** Null when nothing follows or nobody can say. */
    @nullable String next;
}
