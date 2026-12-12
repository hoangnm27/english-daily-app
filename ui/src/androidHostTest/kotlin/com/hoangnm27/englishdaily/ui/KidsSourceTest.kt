package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Source checks on the kids screens (3.21.0): roles on every tappable box, one nav pair, no dialog for the reward. */
class KidsSourceTest {
    private val kids = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/kids").walkTopDown().filter { it.extension == "kt" }.toList()

    private fun code(f: File) = f.readLines().filterNot { it.trimStart().let { t -> t.startsWith("*") || t.startsWith("//") || t.startsWith("/*") } }.joinToString("\n")

    @Test fun everyTappableBoxGoesThroughKidClick() {
        assertTrue("kids sources not found", kids.size >= 5)
        // `\.clickable\s*[({]` also catches the `.clickable(enabled = ...)` form, which the six guarded boxes used.
        val clickable = Regex("""\.clickable\s*[({]""")
        val outside = kids.filter { it.name != "KidParts.kt" }.filter { clickable.containsMatchIn(code(it)) }.map { it.name }
        assertTrue("plain .clickable in $outside", outside.isEmpty())
        assertEquals("kidClick is the one place that clicks", 1, clickable.findAll(code(kids.single { it.name == "KidParts.kt" })).count())
    }

    @Test fun theNavButtonsAreOneSharedComposable() {
        val literal = Regex("""Text\("(Trước|Tiếp)"""")
        val outside = kids.filter { it.name != "KidParts.kt" }.filter { literal.containsMatchIn(code(it)) }.map { it.name }
        assertTrue("a Trước/Tiếp button outside KidNavButtons: $outside", outside.isEmpty())
        listOf("KidActivities.kt").forEach { n ->
            assertEquals("$n uses KidNavButtons for words, story and phrases", 3, Regex("""KidNavButtons\(""").findAll(code(kids.single { it.name == n })).count())
        }
    }

    @Test fun theRewardIsAnOverlayNotADialogAndFollowsReduceMotion() {
        val app = code(kids.single { it.name == "KidsApp.kt" })
        assertTrue("the reward is not an AlertDialog", "AlertDialog" !in app)
        assertTrue("the overlay is drawn by KidsApp", "RewardOverlay(" in app)
        assertTrue("content under the overlay is cleared from the semantics tree", "clearAndSetSemantics" in app)
        val reward = code(kids.single { it.name == "KidReward.kt" })
        assertTrue("Back closes the overlay", "PlatformBackHandler(enabled = true, onBack = onDismiss)" in reward)
        assertTrue("reduce motion is read", "platform.reduceMotion" in reward)
        assertTrue("one confirming haptic", "HapticFeedbackType.Confirm" in reward)
        val parts = code(kids.single { it.name == "KidParts.kt" })
        assertTrue("the shake follows reduce motion", "platform.reduceMotion" in parts && "HapticFeedbackType.Reject" in parts)
        val games = code(kids.single { it.name == "KidGames.kt" })
        assertTrue("the memory flip snaps under reduce motion", "snap()" in games && "rotationY = angle" in games)
    }

    @Test fun theThreeAnswerGamesShakeOnAWrongPick() {
        val acts = code(kids.single { it.name == "KidActivities.kt" })
        assertEquals(3, Regex("""shakeOnWrong\(""").findAll(acts).count())
    }
}
