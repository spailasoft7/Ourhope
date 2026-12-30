package com.spaila.ourhope.model

fun speechFor(time: TimeOfDay): List<String> = when (time) {
    TimeOfDay.MORNING -> listOf(
        "Good morning! ♥", "Did you sleep well?", "Stretch with me and the cat!",
        "Drink some water first, okay?", "Today can be a gentle day.", "I'm happy you're here.","Don't forget to pray."
    )
    TimeOfDay.AFTERNOON -> listOf(
        "How is your day going?", "This page is a good one!", "Time for a little break?",
        "Have you eaten something?", "You're doing better than you think.", "Want to write about today?"
    )
    TimeOfDay.EVENING -> listOf(
        "Tea tastes better at sunset.", "Look at that sky!", "What made you smile today?","You look so adorable",
        "You made it through today ♥", "Let's slow down now.", "Save a memory in the gallery?","One verse doesn't hurt darling."
    )
    TimeOfDay.NIGHT -> listOf(
        "It's cosy tonight...", "Don't stay up too late, okay?", "Tomorrow is a fresh page.",
        "I saved you a warm spot.", "Rest well. You matter.", "Sweet dreams ♥","God bless you ♥"
    )
}
