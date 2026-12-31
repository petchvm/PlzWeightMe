package com.plzweightme

import android.app.Application
import android.content.Context
import com.plzweightme.background.Notes
import com.plzweightme.background.Reminder
import com.plzweightme.background.Weekly
import com.plzweightme.data.Prefs
import com.plzweightme.data.Store
import com.plzweightme.ui.WeightWidget

class App : Application() {
    val store by lazy { Store(this) { WeightWidget.update(this) } }
    val prefs by lazy { Prefs(this) }
    val poster by lazy { Poster(this) }
    val undo by lazy { Undo(this) }

    override fun onCreate() {
        super.onCreate()
        Notes.createChannels(this)
        Reminder.plan(this)
        Weekly.plan(this)
    }
}

val Context.app get() = applicationContext as App
