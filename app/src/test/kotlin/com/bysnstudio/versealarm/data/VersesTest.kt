package com.bysnstudio.versealarm.data

import com.bysnstudio.versealarm.App
import com.bysnstudio.versealarm.puzzle.TOP_LEVEL
import com.bysnstudio.versealarm.puzzle.makePuzzle
import com.bysnstudio.versealarm.puzzle.tokenize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VersesTest {
    private val app = RuntimeEnvironment.getApplication() as App

    @Test fun everyVerseMakesAPuzzleAtEveryLevel() {
        val verses = app.verses
        assertTrue(verses.size > 400)
        assertEquals(verses.size, verses.map { it.ref }.toSet().size)
        for (t in Translation.entries) {
            val texts = verses.map { it.text(t) }
            for (v in verses) for (level in 1..TOP_LEVEL) {
                val p = makePuzzle(v.text(t), level, texts.take(20) - v.text(t))
                assertEquals("${v.ref} $t", p.blanks.size + 2, p.tiles.size)
            }
        }
    }

    @Test fun startsWithShortVerses() {
        for (v in app.verses.take(80)) assertTrue(v.ref, tokenize(v.kjv).count { it.isWord } <= 30)
    }

    @Test fun progressSurvivesARestart() {
        val day = LocalDate.of(2026, 12, 24)
        val store = app.progress
        val first = store.current(app.verses)
        store.finished(first.ref, 0, false, day)
        store.finished(first.ref, 0, false, day.plusDays(1))
        store.use(Translation.WEB)
        val again = ProgressStore(app)
        assertEquals(2, again.of(first.ref).level)
        assertEquals(store.progress, again.progress)
        assertEquals(Translation.WEB, again.translation)
        again.choose(app.verses[5].ref)
        assertEquals(app.verses[5], ProgressStore(app).current(app.verses))
    }

    @Test fun brokenProgressStartsOver() {
        app.earlyStorage().getSharedPreferences("progress", 0).edit().putString("verses", "{oops").commit()
        assertEquals(app.verses.first(), ProgressStore(app).current(app.verses))
    }
}
