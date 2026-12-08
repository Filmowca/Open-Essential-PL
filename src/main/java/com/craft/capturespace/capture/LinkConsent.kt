package com.craft.capturespace.capture

import android.app.Activity
import android.app.AlertDialog
import com.craft.capturespace.App

/**
 * Asked once, on the first shared link: may the app read that link's public page?
 * The answer is saved as the "Fetch previews for links I share" setting and can be changed there.
 */
object LinkConsent {
    const val TITLE = "Pobierać podglądy linków?"
    const val MESSAGE = "Aby lepiej opisywać udostępniane linki, Open Essential może odczytywać publiczne dane strony: jej tytuł, " +
        "opis oraz miniaturę podglądu. Wysyłane jest wyłącznie żądanie pod adres linku — Twoje notatki i nagrania nigdy nie opuszczają telefonu. " +
        "Treści prywatne i wymagające logowania są pomijane.\n\nMożesz to w każdej chwili zmienić w Ustawienia › Linki."

    fun show(a: Activity, onAnswer: (Boolean) -> Unit) {
        var answered = false
        val answer = { fetch: Boolean ->
            if (!answered) {
                answered = true
                App.instance.settings.linkPreviews = if (fetch) "on" else "off"
                onAnswer(fetch)
            }
        }
        AlertDialog.Builder(a)
            .setTitle(TITLE)
            .setMessage(MESSAGE)
            .setPositiveButton("Pobieraj podglądy") { _, _ -> answer(true) }
            .setNegativeButton("Nie teraz") { _, _ -> answer(false) }
            // Dismissed without a choice: nothing is fetched and the question comes back next time.
            .setOnCancelListener { if (!answered) { answered = true; onAnswer(false); App.instance.settings.linkPreviews = "ask" } }
            .show()
    }
}
