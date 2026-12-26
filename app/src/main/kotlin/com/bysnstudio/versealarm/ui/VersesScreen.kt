package com.bysnstudio.versealarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.data.Translation
import com.bysnstudio.versealarm.data.Verse
import com.bysnstudio.versealarm.puzzle.Game
import com.bysnstudio.versealarm.puzzle.HELP_AFTER_MISTAKES
import com.bysnstudio.versealarm.puzzle.Progress
import com.bysnstudio.versealarm.puzzle.TOP_LEVEL
import com.bysnstudio.versealarm.puzzle.fold
import com.bysnstudio.versealarm.puzzle.makePuzzle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersesScreen(
    verses: List<Verse>, learning: Verse?, next: Verse, progress: Map<String, Progress>, translation: Translation,
    onTranslation: (Translation) -> Unit, onOpen: (Verse) -> Unit,
) {
    var search by rememberSaveable { mutableStateOf("") }
    val found = remember(verses, search, translation) {
        val q = fold(search.trim())
        if (q.isEmpty()) verses else verses.filter { q in fold(it.ref) || q in fold(it.text(translation)) }
    }
    val (learned, rest) = found.partition { progress[it.ref]?.learned == true }
    // Upcoming verses in the order they'll come: from the one being learned on, then around to the start.
    val at = verses.indexOf(learning)
    val upcoming = if (search.isBlank()) rest.sortedBy { (verses.indexOf(it) - at).mod(verses.size) }.filter { it != learning } else rest

    Column(Modifier.fillMaxSize()) {
        TitleBar("Verses") {
            SingleChoiceSegmentedButtonRow(Modifier.padding(end = 8.dp)) {
                Translation.entries.forEachIndexed { i, t ->
                    SegmentedButton(
                        t == translation, { onTranslation(t) }, SegmentedButtonDefaults.itemShape(i, Translation.entries.size),
                        Modifier.heightIn(min = 48.dp),
                    ) { Text(t.label) }
                }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (search.isBlank()) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (next != learning) {
                        SectionTitle("Next alarm, a review")
                        VerseCard(next, translation, progress[next.ref]) { onOpen(next) }
                    }
                    if (learning != null) {
                        SectionTitle("Learning now")
                        VerseCard(learning, translation, progress[learning.ref] ?: Progress(), full = true) { onOpen(learning) }
                    }
                }
            }
            item {
                OutlinedTextField(
                    search, { search = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    label = { Text("Search ${verses.size} verses") }, singleLine = true,
                )
            }
            if (found.isEmpty()) item {
                Text("No verse matches “${search.trim()}”.", style = MaterialTheme.typography.bodyLarge)
            }
            if (learned.isNotEmpty()) {
                item { SectionTitle("Learned (${learned.size})") }
                items(learned, key = { it.ref }) { VerseCard(it, translation, progress[it.ref]) { onOpen(it) } }
            }
            if (upcoming.isNotEmpty()) {
                item { SectionTitle(if (search.isBlank()) "Up next" else "Not learned yet") }
                items(upcoming, key = { it.ref }) { VerseCard(it, translation, progress[it.ref]) { onOpen(it) } }
            }
        }
    }
}

@Composable
private fun VerseCard(verse: Verse, t: Translation, progress: Progress?, full: Boolean = false, onClick: () -> Unit) = Surface(
    onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(verse.ref, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (progress != null) Text(
                if (progress.learned) backText(progress, LocalDate.now()) else "Level ${progress.level} of $TOP_LEVEL",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            if (full) verse.text(t) else verse.text(t).replace('\n', ' '),
            maxLines = if (full) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
            style = if (full) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            color = if (full) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** When a learned verse is reviewed. */
private fun backText(p: Progress, today: LocalDate): String = p.due.let { due ->
    if (due == null || due <= today) "Review due" else "Back on ${due.format(DateTimeFormatter.ofPattern("d MMM"))}"
}

/** [next] is the verse the next alarm asks for. */
@Composable
fun VerseScreen(
    verse: Verse, t: Translation, progress: Progress, isLearning: Boolean, next: Verse,
    onLearn: () -> Unit, onPractice: () -> Unit, onBack: () -> Unit,
) =
    Column(Modifier.fillMaxSize()) {
        TitleBar(verse.ref, onBack)
        FullVerse("${verse.ref}, ${t.label}", verse.text(t), Modifier.weight(1f).padding(horizontal = 20.dp))
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    progress.learned -> "Learned in ${progress.mornings - progress.reviews} mornings. " +
                        if (next == verse) "Your next alarm reviews it." else backText(progress, LocalDate.now()) + "."
                    isLearning && next != verse -> "Your next alarm reviews ${next.ref}. After that it's back to this one."
                    isLearning -> "Your next alarm asks for this one. ${nextStep(progress)}"
                    else -> "Not started yet.".takeIf { progress.mornings == 0 } ?: nextStep(progress)
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isLearning) QuietButton(if (progress.learned) "Learn it again" else "Learn this one now", Modifier.fillMaxWidth(), onLearn)
            BigButton("Practice", Modifier.fillMaxWidth(), onClick = onPractice)
        }
    }

/** The same puzzle as the alarm, without the noise. Doesn't count towards levels. */
@Composable
fun PracticeScreen(verse: Verse, t: Translation, startLevel: Int, others: List<Verse>, onBack: () -> Unit) {
    var level by rememberSaveable { mutableStateOf(startLevel) }
    var round by remember { mutableStateOf(0) }
    var game by remember(level, round) { mutableStateOf(Game(makePuzzle(verse.text(t), level, (others - verse).map { it.text(t) }))) }
    Column(Modifier.fillMaxSize()) {
        TitleBar("Practice, level $level", onBack)
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp)) {
            if (!game.done) {
                PuzzleView(verse.ref, game, game.mistakes >= HELP_AFTER_MISTAKES, { game = game.tap(it) }, { game = game.help() }, Modifier.weight(1f))
            } else {
                FullVerse(verse.ref, verse.text(t), Modifier.weight(1f))
                Text(
                    when (game.mistakes) { 0 -> "No mistakes."; 1 -> "1 mistake."; else -> "${game.mistakes} mistakes." } +
                        " Practice doesn't change your level.",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                QuietButton("Again", Modifier.fillMaxWidth()) { round++ }
                if (level < TOP_LEVEL) QuietButton("Try level ${level + 1}", Modifier.fillMaxWidth()) { level++ }
                BigButton("Done", Modifier.fillMaxWidth(), onClick = onBack)
            }
        }
    }
}
