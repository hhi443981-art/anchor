package com.developer.anchor.ui.intervention

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.developer.anchor.data.AnchorSettings
import com.developer.anchor.domain.GiveUpChoice
import com.developer.anchor.domain.GiveUpMoment
import com.developer.anchor.domain.GiveUpPlace
import com.developer.anchor.domain.GiveUpReply
import com.developer.anchor.domain.Step
import com.developer.anchor.domain.dayNumber
import com.developer.anchor.domain.giveUpStep
import com.developer.anchor.domain.interventionSteps
import com.developer.anchor.ui.AnchorScreen
import com.developer.anchor.ui.ChoiceButtons
import com.developer.anchor.ui.Muted
import com.developer.anchor.ui.PrimaryButton
import com.developer.anchor.ui.SecondaryButton
import com.developer.anchor.ui.uiText
import java.time.LocalDate

@Composable
fun InterventionScreen(
    settings: AnchorSettings,
    practice: Boolean,
    host: String,
    onClose: () -> Unit,
    onBackToAnchor: () -> Unit,
    onLetPass: () -> Unit,
) {
    val text = uiText()
    val puzzleOn by rememberSaveable { mutableStateOf(settings.puzzleEnabled) }
    val steps = interventionSteps(puzzleOn)
    var index by rememberSaveable { mutableIntStateOf(0) }
    var rating by rememberSaveable { mutableIntStateOf(0) }
    var breathCycles by rememberSaveable { mutableIntStateOf(0) }
    var tileText by rememberSaveable { mutableStateOf((1..9).shuffled().joinToString(",")) }
    var puzzleNext by rememberSaveable { mutableIntStateOf(1) }
    var puzzleNoteKey by rememberSaveable { mutableStateOf("") }
    var placeName by rememberSaveable { mutableStateOf(GiveUpPlace.Question.name) }
    var choiceName by rememberSaveable { mutableStateOf("") }
    val choice = when (choiceName) {
        GiveUpChoice.Yes.name -> GiveUpChoice.Yes
        GiveUpChoice.No.name -> GiveUpChoice.No
        else -> null
    }
    val place = runCatching { GiveUpPlace.valueOf(placeName) }.getOrDefault(GiveUpPlace.Question)
    val moment = GiveUpMoment(place = place, choice = choice)
    val step = steps[index.coerceIn(0, steps.lastIndex)]
    val day = dayNumber(settings.goalStartEpochDay, LocalDate.now().toEpochDay(), settings.seenEpochDay)
    val dayLine = text.dayOf(day, settings.goalName)
    val site = host.ifBlank { text.listedSiteFallback }
    val puzzleNote = when (puzzleNoteKey) {
        "restart" -> text.beginAgainFrom1
        "done" -> text.thatsIt
        else -> ""
    }

    fun reply(answer: GiveUpReply) {
        val result = giveUpStep(moment, answer)
        placeName = result.moment.place.name
        choiceName = result.moment.choice?.name.orEmpty()
        if (result.recordLetPass) onLetPass()
    }

    BackHandler {
        when (moment.place) {
            GiveUpPlace.Outcome -> {
                placeName = GiveUpPlace.Question.name
                choiceName = ""
            }
            GiveUpPlace.Confirm -> reply(GiveUpReply.GoBack)
            GiveUpPlace.Question -> if (index > 0) index -= 1 else onClose()
        }
    }

    AnchorScreen {
        Spacer(Modifier.height(12.dp))
        if (practice) {
            Muted(text.practiceBanner)
            Spacer(Modifier.height(8.dp))
        }
        if (moment.place == GiveUpPlace.Question) {
            Text(
                text.stepOf(index + 1, steps.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            when (moment.place) {
                GiveUpPlace.Outcome -> {
                    if (choice != null) Outcome(choice, day, settings.goalName, practice)
                }
                GiveUpPlace.Confirm -> {
                    Text(text.keepClosed, style = MaterialTheme.typography.headlineLarge)
                }
                GiveUpPlace.Question -> when (step) {
                    Step.Pause -> {
                        Text(dayLine, style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(16.dp))
                        Text(text.pauseHere, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Muted(text.pauseCatch(site))
                    }
                    Step.Intensity -> {
                        Text(text.urgeQuestion, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Muted(text.urgeScale)
                        Spacer(Modifier.height(20.dp))
                        IntensityGrid(rating) { rating = it }
                    }
                    Step.Breathe -> {
                        Text(text.breatheSlowly, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Muted(text.breatheGuide)
                        Spacer(Modifier.height(28.dp))
                        BreathCircle(onCycle = { breathCycles += 1 })
                    }
                    Step.Notice -> {
                        Text(text.noticeSensations, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(12.dp))
                        Text(text.noticeBody, style = MaterialTheme.typography.bodyLarge)
                    }
                    Step.Reminder -> {
                        Text(text.peak, style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(16.dp))
                        Text(text.fade, style = MaterialTheme.typography.bodyLarge)
                    }
                    Step.Actions -> {
                        Text(text.bodyTitle, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(16.dp))
                        ActionLine(text.actionPushups)
                        ActionLine(text.actionShower)
                        ActionLine(text.actionWalk)
                        Spacer(Modifier.height(8.dp))
                        Muted(text.actionEnough)
                    }
                    Step.Puzzle -> {
                        Text(text.puzzleTitle, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Muted(text.puzzleGuide)
                        Spacer(Modifier.height(16.dp))
                        PuzzleGrid(
                            tiles = tileText.split(",").mapNotNull { it.toIntOrNull() },
                            next = puzzleNext,
                            onTap = { value ->
                                if (puzzleNext > 9) return@PuzzleGrid
                                if (value != puzzleNext) {
                                    puzzleNext = 1
                                    puzzleNoteKey = "restart"
                                } else {
                                    puzzleNext = value + 1
                                    puzzleNoteKey = if (value == 9) "done" else ""
                                }
                            },
                        )
                        if (puzzleNote.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Muted(puzzleNote)
                        }
                    }
                    Step.Choice -> {
                        Text(text.giveUp, style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(12.dp))
                        Muted(text.giveUpMeaning)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        when {
            moment.place == GiveUpPlace.Outcome && choice == GiveUpChoice.Yes ->
                PrimaryButton(text.done, onClose)
            moment.place == GiveUpPlace.Outcome && choice == GiveUpChoice.No ->
                PrimaryButton(text.backToAnchor, onBackToAnchor)
            moment.place == GiveUpPlace.Confirm -> {
                PrimaryButton(text.letItPass, onClick = { reply(GiveUpReply.LetItPass) })
                Spacer(Modifier.height(12.dp))
                SecondaryButton(text.goBack, onClick = { reply(GiveUpReply.GoBack) })
            }
            step == Step.Choice -> {
                ChoiceButtons(
                    yes = text.yes,
                    no = text.no,
                    onYes = { reply(GiveUpReply.Yes) },
                    onNo = { reply(GiveUpReply.No) },
                )
            }
            else -> {
                val enabled = when (step) {
                    Step.Intensity -> rating in 1..10
                    Step.Breathe -> breathCycles >= 1
                    Step.Puzzle -> puzzleNext > 9
                    else -> true
                }
                val hint = when {
                    step == Step.Intensity && !enabled -> text.chooseNumber
                    step == Step.Breathe && !enabled -> text.oneBreathFirst
                    step == Step.Puzzle && !enabled -> text.finishSequence
                    else -> null
                }
                hint?.let {
                    Text(
                        it,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                PrimaryButton(
                    text = text.continueLabel,
                    enabled = enabled,
                    onClick = { if (index < steps.lastIndex) index += 1 },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Outcome(choice: GiveUpChoice, day: Int, goal: String, practice: Boolean) {
    val text = uiText()
    Text(text.outcomeHeadline(choice), style = MaterialTheme.typography.headlineLarge)
    Spacer(Modifier.height(16.dp))
    Text(text.stillDay(day, goal), style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(8.dp))
    when (choice) {
        GiveUpChoice.Yes -> Text(text.siteStaysClosed, style = MaterialTheme.typography.bodyLarge)
        GiveUpChoice.No -> {
            Text(text.countUnchangedSiteClosed, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(12.dp))
            Muted(text.turnProtectionOffHint)
        }
    }
    if (practice) {
        Spacer(Modifier.height(12.dp))
        Muted(text.practiceNotCounted)
    }
}

@Composable
private fun ActionLine(text: String) {
    Text("·  $text", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
private fun IntensityGrid(selected: Int, onSelect: (Int) -> Unit) {
    val text = uiText()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (1..10).chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { number ->
                    val on = number == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (on) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { onSelect(number) }
                            .semantics { contentDescription = text.urgeStrength(number) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            number.toString(),
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BreathCircle(onCycle: () -> Unit) {
    val text = uiText()
    val scale = remember { Animatable(0.76f) }
    var breathingIn by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            breathingIn = true
            scale.animateTo(1f, tween(4_000, easing = FastOutSlowInEasing))
            breathingIn = false
            scale.animateTo(0.76f, tween(6_000, easing = FastOutSlowInEasing))
            onCycle()
        }
    }
    val label = if (breathingIn) text.breatheIn else text.breatheOut
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(180.dp)
                .scale(scale.value)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PuzzleGrid(tiles: List<Int>, next: Int, onTap: (Int) -> Unit) {
    val text = uiText()
    if (tiles.size != 9) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { value ->
                    val done = value < next
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (done) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { onTap(value) }
                            .semantics { contentDescription = text.numberLabel(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            value.toString(),
                            fontSize = 22.sp,
                            color = if (done) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
