package com.bysnstudio.versealarm.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bysnstudio.versealarm.puzzle.Game

private const val BLANK = "\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0\u00a0"

/** The verse on top, the word tiles at the bottom where a thumb reaches. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PuzzleView(reference: String, game: Game, helpReady: Boolean, onTap: (Int) -> Unit, onHelp: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val half = maxHeight * 0.5f
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            val scroll = rememberScrollState()
            val bank = rememberScrollState()
            Column(Modifier.weight(1f).verticalScroll(scroll), Arrangement.spacedBy(8.dp)) {
                Text(reference, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                VerseWithBlanks(game, scroll)
            }
            // Also says it in words, for anyone who can't see the shake.
            Text(
                when {
                    game.wrong != null -> "Not “${game.puzzle.tiles[game.wrong]}”. Try another word."
                    else -> "Tap the next word. ${game.puzzle.blanks.size - game.filled} to go."
                } + if (bank.canScrollForward) " Scroll for more words." else "",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (helpReady && !game.helped) QuietButton("Show the missing words", Modifier.fillMaxWidth(), onHelp)
            FlowRow(
                Modifier.fillMaxWidth().heightIn(max = half).verticalScroll(bank),
                Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp),
            ) {
                game.puzzle.tiles.forEachIndexed { i, word ->
                    Tile(word, used = i in game.used, wrongTaps = if (game.wrong == i) game.mistakes else 0) { onTap(i) }
                }
            }
        }
    }
}

@Composable
private fun VerseWithBlanks(game: Game, scroll: ScrollState) {
    val filled = SpanStyle(MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    val next = SpanStyle(MaterialTheme.colorScheme.onPrimary, background = MaterialTheme.colorScheme.primary)
    val later = SpanStyle(MaterialTheme.colorScheme.onSurfaceVariant, background = MaterialTheme.colorScheme.surfaceContainerHighest)
    var nextStart = 0
    val text: AnnotatedString = buildAnnotatedString {
        game.puzzle.tokens.forEachIndexed { i, token ->
            val blank = game.puzzle.blanks.indexOf(i)
            when {
                blank < 0 -> append(token.text)
                blank < game.filled -> withStyle(filled) { append(token.text) }
                else -> {
                    if (i == game.current) nextStart = length
                    withStyle(if (i == game.current) next else later) {
                        append(if (game.helped) "\u00a0${token.text}\u00a0" else BLANK)
                    }
                }
            }
        }
    }
    val spoken = game.puzzle.tokens.mapIndexed { i, token ->
        val blank = game.puzzle.blanks.indexOf(i)
        when {
            blank < game.filled || game.helped -> token.text
            i == game.current -> "next blank"
            else -> "blank"
        }
    }.joinToString("")

    // Keep the blank being filled in view when a long verse scrolls.
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    LaunchedEffect(game.filled, layout?.size) {
        val l = layout ?: return@LaunchedEffect
        val line = l.getLineForOffset(nextStart.coerceAtMost(l.layoutInput.text.length))
        scroll.animateScrollTo((l.getLineTop(line) - scroll.viewportSize / 3).toInt().coerceAtLeast(0))
    }
    Text(
        text, Modifier.semantics { contentDescription = spoken }, onTextLayout = { layout = it },
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
    )
}

@Composable
private fun Tile(word: String, used: Boolean, wrongTaps: Int, onClick: () -> Unit) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(wrongTaps) {
        if (wrongTaps > 0) for (x in listOf(10f, -8f, 6f, -4f, 0f)) shake.animateTo(x, tween(45))
    }
    Surface(
        // Used tiles keep their place, so the others never move under your thumb.
        onClick, Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) }.alpha(if (used) 0.25f else 1f), enabled = !used,
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(if (wrongTaps > 0) 2.dp else 1.dp, if (wrongTaps > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline),
    ) {
        Box(Modifier.heightIn(min = 56.dp).widthIn(min = 64.dp).padding(horizontal = 16.dp), Alignment.Center) {
            Text(word, style = MaterialTheme.typography.titleLarge)
        }
    }
}
