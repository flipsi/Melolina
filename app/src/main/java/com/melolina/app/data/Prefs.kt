package com.melolina.app.data

import android.content.Context

/** The single SharedPreferences file all persisted state lives in. */
internal fun Context.prefs() = getSharedPreferences("melolina", Context.MODE_PRIVATE)
