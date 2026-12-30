package com.spaila.ourhope.model

import java.time.LocalTime

enum class TimeOfDay {
    MORNING, AFTERNOON, EVENING, NIGHT;

    fun next(): TimeOfDay = values()[(ordinal + 1) % values().size]

    companion object {
        fun now(): TimeOfDay = when (LocalTime.now().hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..19 -> EVENING
            else -> NIGHT
        }
    }
}

enum class Screen(val title: String) {
    HOME("Home"), JOURNAL("My Journal"), GALLERY("Gallery"), SURPRISES("Surprises"), LOOK_FORWARD("Things to Look Forward To")
}
