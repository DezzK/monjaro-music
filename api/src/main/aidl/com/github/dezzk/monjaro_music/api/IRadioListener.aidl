package com.github.dezzk.monjaro_music.api;

import com.github.dezzk.monjaro_music.api.RadioReport;

oneway interface IRadioListener {
    void onRadio(in RadioReport radio);
}
