plugins {
    id("com.android.application") version "9.4.1" apply false
    id("com.google.gms.google-services") version "4.4.3" apply false
}

tasks.register<Copy>("publishScreenshots") {
    from(".emulator/screenshots")
    into("docs/screenshots")
    include("home.png", "fridge.png", "admin.png", "family-fridge.png", "reminders.png", "planned-recipe.png", "day-plan-composer.png", "day-plan-preview.png", "reservation-ranked.png", "reservation-fridge.png", "cuisine-vietnamese.png", "cuisine-international.png", "vietnamese-source-amounts.png")
}
