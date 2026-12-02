package com.developer.anchor.domain

object Copy {
    const val PEAK = "This will peak and pass in 5–20 minutes."
    const val FADE = "Most urges fade if they are not fed."
    const val GIVE_UP = "Are you ready to give up?"
    const val KEEP_CLOSED = "This feeling will peak and pass. Keep the site closed?"
    const val LET_IT_PASS = "Let it pass"
    const val GO_BACK = "Go back"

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
 * Yes is not the outcome. It asks once more, and only "Let it pass" reaches
 * the Yes outcome. "Go back" returns to the question.
 * Visiting the site later means turning protection off. That asks first, separately
 * from this question, and going ahead starts day 1. The pause itself still does not change the day.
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

/** Where the give-up question is. Yes stops on [Confirm] before any outcome. */
enum class GiveUpPlace {
    Question,
    Confirm,
    Outcome,
}

data class GiveUpMoment(
    val place: GiveUpPlace = GiveUpPlace.Question,
    val choice: GiveUpChoice? = null,
)

enum class GiveUpReply {
    Yes,
    No,
    LetItPass,
    GoBack,
}

data class GiveUpStepResult(
    val moment: GiveUpMoment,
    /** True only for "Let it pass". Yes, Go back, and No do not record it. */
    val recordLetPass: Boolean,
    val dayCountChanges: Boolean,
    val siteStaysBlocked: Boolean,
)

/**
 * Yes means let the urge pass and keep the site closed. It opens a confirmation,
 * not the outcome and not a way through to the site.
 *
 * "Let it pass" shows the existing Yes outcome. The site stays blocked and the
 * day count does not change. "Go back" returns to the Yes/No question and does
 * not record a let-pass. No is unchanged.
 */
fun giveUpStep(moment: GiveUpMoment, reply: GiveUpReply): GiveUpStepResult {
    val next = when (moment.place) {
        GiveUpPlace.Question -> when (reply) {
            GiveUpReply.Yes -> GiveUpMoment(place = GiveUpPlace.Confirm)
            GiveUpReply.No -> GiveUpMoment(place = GiveUpPlace.Outcome, choice = GiveUpChoice.No)
            GiveUpReply.LetItPass, GiveUpReply.GoBack -> moment
        }
        GiveUpPlace.Confirm -> when (reply) {
            GiveUpReply.LetItPass -> GiveUpMoment(place = GiveUpPlace.Outcome, choice = GiveUpChoice.Yes)
            GiveUpReply.GoBack -> GiveUpMoment(place = GiveUpPlace.Question)
            GiveUpReply.Yes, GiveUpReply.No -> moment
        }
        GiveUpPlace.Outcome -> moment
    }
    val confirmed = moment.place == GiveUpPlace.Confirm && reply == GiveUpReply.LetItPass
    return GiveUpStepResult(
        moment = next,
        recordLetPass = confirmed,
        dayCountChanges = false,
        siteStaysBlocked = true,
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
