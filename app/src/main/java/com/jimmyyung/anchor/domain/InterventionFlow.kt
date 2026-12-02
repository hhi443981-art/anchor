package com.jimmyyung.anchor.domain

object Copy {
    const val PEAK = "This will peak and pass in 5–20 minutes."
    const val FADE = "Most urges fade if they are not fed."
    const val GIVE_UP = "Are you ready to give up?"

    fun dayOf(day: Int, goal: String) = "This is day $day of $goal."
}

enum class Step {
    Pause,
    Intensity,
    Breathe,
    Notice,
    Reminder,
    Actions,
    Puzzle,
    Choice,
}

fun interventionSteps(puzzleEnabled: Boolean): List<Step> = buildList {
    add(Step.Pause)
    add(Step.Intensity)
    add(Step.Breathe)
    add(Step.Notice)
    add(Step.Reminder)
    add(Step.Actions)
    if (puzzleEnabled) add(Step.Puzzle)
    add(Step.Choice)
}

enum class GiveUpChoice {
    Yes,
    No,
}

data class GiveUpOutcome(
    val dayCountChanges: Boolean,
    val siteStaysBlocked: Boolean,
    val headline: String,
)

/**
 * "Give up" means give up the urge and leave the site closed.
 * Neither answer changes the day count. The site stays blocked either way.
 * Visiting it later means turning protection off, which is allowed and still does not change the day.
 */
fun giveUpOutcome(choice: GiveUpChoice): GiveUpOutcome = when (choice) {
    GiveUpChoice.Yes -> GiveUpOutcome(
        dayCountChanges = false,
        siteStaysBlocked = true,
        headline = "You let it pass.",
    )
    GiveUpChoice.No -> GiveUpOutcome(
        dayCountChanges = false,
        siteStaysBlocked = true,
        headline = "Not yet. That is all right.",
    )
}

/**
 * One pause at a time. The brief has no cooldown: after a pause hides, the next
 * listed site can open another one immediately.
 *
 * [coalesceMs] only collapses duplicate notices of the same visit (a DNS lookup
 * and the address bar, or several subdomains) before the pause is on screen.
 * [onHidden] clears that, so it is not a quiet window.
 */
class InterventionGate(
    private val nowMs: () -> Long,
    private val coalesceMs: Long = 1_500L,
) {
    private val lock = Any()
    private var visible: Boolean = false
    private var pendingUntil: Long = 0L

    fun shouldLaunch(): Boolean = synchronized(lock) {
        val now = nowMs()
        if (visible) return false
        if (now < pendingUntil) return false
        pendingUntil = now + coalesceMs
        true
    }

    fun markVisible() = synchronized(lock) {
        visible = true
        pendingUntil = 0L
    }

    fun onHidden() = synchronized(lock) {
        visible = false
        pendingUntil = 0L
    }
}

data class PuzzleBoard(
    val tiles: List<Int>,
    val next: Int,
) {
    val solved: Boolean get() = next > 9
}

fun newPuzzle(random: kotlin.random.Random = kotlin.random.Random.Default): PuzzleBoard {
    return PuzzleBoard(tiles = (1..9).shuffled(random), next = 1)
}

fun tapPuzzle(board: PuzzleBoard, value: Int): PuzzleBoard {
    if (board.solved) return board
    if (value != board.next) return board.copy(next = 1)
    return board.copy(next = value + 1)
}
