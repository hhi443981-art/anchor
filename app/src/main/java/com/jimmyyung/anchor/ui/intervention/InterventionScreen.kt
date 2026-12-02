package com.jimmyyung.anchor.ui.intervention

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
import com.jimmyyung.anchor.data.AnchorSettings
import com.jimmyyung.anchor.domain.Copy
import com.jimmyyung.anchor.domain.GiveUpChoice
import com.jimmyyung.anchor.domain.GiveUpMoment
import com.jimmyyung.anchor.domain.GiveUpPlace
import com.jimmyyung.anchor.domain.GiveUpReply
import com.jimmyyung.anchor.domain.Step
import com.jimmyyung.anchor.domain.dayNumber
import com.jimmyyung.anchor.domain.giveUpOutcome
import com.jimmyyung.anchor.domain.giveUpStep
import com.jimmyyung.anchor.domain.interventionSteps
import com.jimmyyung.anchor.ui.AnchorScreen
import com.jimmyyung.anchor.ui.ChoiceButtons
import com.jimmyyung.anchor.ui.Muted
import com.jimmyyung.anchor.ui.PrimaryButton
import com.jimmyyung.anchor.ui.SecondaryButton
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
    val puzzleOn by rememberSaveable { mutableStateOf(settings.puzzleEnabled) }
    val steps = interventionSteps(puzzleOn)
    var index by rememberSaveable { mutableIntStateOf(0) }
    var rating by rememberSaveable { mutableIntStateOf(0) }
    var breathCycles by rememberSaveable { mutableIntStateOf(0) }
    var tileText by rememberSaveable { mutableStateOf((1..9).shuffled().joinToString(",")) }
    var puzzleNext by rememberSaveable { mutableIntStateOf(1) }
    var puzzleNote by rememberSaveable { mutableStateOf("") }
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
    val dayLine = Copy.dayOf(day, settings.goalName)
    val site = host.ifBlank { "a site you listed" }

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
            Muted("Practice. Nothing is blocked, and this is not counted.")
            Spacer(Modifier.height(8.dp))
        }
        if (moment.place == GiveUpPlace.Question) {
            Text(
                "${index + 1} of ${steps.size}",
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
                    Text(Copy.KEEP_CLOSED, style = MaterialTheme.typography.headlineLarge)
                }
                GiveUpPlace.Question -> when (step) {
                    Step.Pause -> {
                        Text(dayLine, style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(16.dp))
                        Text("Pause here.", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Muted("$site is a site you asked Anchor to catch. You do not have to decide anything yet.")
                    }
                    Step.Intensity -> {
                        Text("How strong is the urge?", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Muted("1 is barely there. 10 is as strong as it gets.")
                        Spacer(Modifier.height(20.dp))
                        IntensityGrid(rating) { rating = it }
                    }
                    Step.Breathe -> {
                        Text("Breathe slowly.", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Muted("In through the nose. Out a little longer than the inhale.")
                        Spacer(Modifier.height(28.dp))
                        BreathCircle(onCycle = { breathCycles += 1 })
                    }
                    Step.Notice -> {
                        Text("Notice the sensations.", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Heat, tightness, restlessness, a pull toward the screen. You can notice them without acting.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Step.Reminder -> {
                        Text(Copy.PEAK, style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(16.dp))
                        Text(Copy.FADE, style = MaterialTheme.typography.bodyLarge)
                    }
                    Step.Actions -> {
                        Text("Something you can do with your body", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(16.dp))
                        ActionLine("50–100 push-ups, squats, or burpees, until you are exhausted")
                        ActionLine("A cold shower")
                        ActionLine("A run or a brisk walk outside")
                        Spacer(Modifier.height(8.dp))
                        Muted("Any one of these is enough. You can also stay seated and continue.")
                    }
                    Step.Puzzle -> {
                        Text("A short puzzle", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Muted("Tap the numbers from 1 to 9. Then the choice.")
                        Spacer(Modifier.height(16.dp))
                        PuzzleGrid(
                            tiles = tileText.split(",").mapNotNull { it.toIntOrNull() },
                            next = puzzleNext,
                            onTap = { value ->
                                if (puzzleNext > 9) return@PuzzleGrid
                                if (value != puzzleNext) {
                                    puzzleNext = 1
                                    puzzleNote = "Begin again from 1."
                                } else {
                                    puzzleNext = value + 1
                                    puzzleNote = if (value == 9) "That's it." else ""
                                }
                            },
                        )
                        if (puzzleNote.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Muted(puzzleNote)
                        }
                    }
                    Step.Choice -> {
                        Text(Copy.GIVE_UP, style = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(12.dp))
                        Muted("Give up this urge, and leave the site closed.")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        when {
            moment.place == GiveUpPlace.Outcome && choice == GiveUpChoice.Yes ->
                PrimaryButton(if (practice) "Done" else "Done", onClose)
            moment.place == GiveUpPlace.Outcome && choice == GiveUpChoice.No ->
                PrimaryButton("Back to Anchor", onBackToAnchor)
            moment.place == GiveUpPlace.Confirm -> {
                PrimaryButton(Copy.LET_IT_PASS, onClick = { reply(GiveUpReply.LetItPass) })
                Spacer(Modifier.height(12.dp))
                SecondaryButton(Copy.GO_BACK, onClick = { reply(GiveUpReply.GoBack) })
            }
            step == Step.Choice -> {
                ChoiceButtons(
                    yes = "Yes",
                    no = "No",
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
                    step == Step.Intensity && !enabled -> "Choose a number."
                    step == Step.Breathe && !enabled -> "One slow breath first."
                    step == Step.Puzzle && !enabled -> "Finish the sequence when you can."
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
                    text = "Continue",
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
    val outcome = giveUpOutcome(choice)
    Text(outcome.headline, style = MaterialTheme.typography.headlineLarge)
    Spacer(Modifier.height(16.dp))
    Text("This is still day $day of $goal.", style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(8.dp))
    when (choice) {
        GiveUpChoice.Yes -> Text("The site stays closed.", style = MaterialTheme.typography.bodyLarge)
        GiveUpChoice.No -> {
            Text(
                "Your count does not change, and the site stays closed.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            Muted("If you still want to open it, turn protection off on the home screen. That is allowed. The day stays the same.")
        }
    }
    if (practice) {
        Spacer(Modifier.height(12.dp))
        Muted("This was practice, so nothing was counted.")
    }
}

@Composable
private fun ActionLine(text: String) {
    Text("·  $text", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
private fun IntensityGrid(selected: Int, onSelect: (Int) -> Unit) {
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
                            .semantics { contentDescription = "Urge strength $number of 10" },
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
    val label = if (breathingIn) "Breathe in" else "Breathe out"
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
                            .semantics { contentDescription = "Number $value" },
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
