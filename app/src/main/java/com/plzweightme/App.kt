package com.plzweightme

import android.app.Application
import android.content.Context
import com.plzweightme.background.Notes
import com.plzweightme.background.Reminder
import com.plzweightme.background.Weekly
import com.plzweightme.data.Prefs
import com.plzweightme.data.Store

class App : Application() {
    val store by lazy { Store(this) }
    val prefs by lazy { Prefs(this) }
    val poster by lazy { Poster(this) }

    override fun onCreate() {
        super.onCreate()
        Notes.createChannels(this)
        Reminder.plan(this)
        Weekly.plan(this)
    }
}

val Context.app get() = applicationContext as App
