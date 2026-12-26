package com.github.dezzk.monjaro_music.api;

import com.github.dezzk.monjaro_music.api.PlayerReport;
import com.github.dezzk.monjaro_music.api.QueueReport;
import com.github.dezzk.monjaro_music.api.TrackReport;

/**
 * The player's state in parts. The track and the queue come only when they changed, always before
 * the onPlayer that completes the change. New methods go to the end.
 */
oneway interface IPlayerListener {
    void onTrack(in TrackReport track);
    void onQueue(in QueueReport queue);
    void onPlayer(in PlayerReport player);
}
