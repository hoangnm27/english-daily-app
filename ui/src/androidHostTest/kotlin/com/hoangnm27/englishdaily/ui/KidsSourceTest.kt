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

    @Test fun listenButtonsOfTheQuizzesDoNotSpeakTheAnswer() {
        val acts = code(kids.single { it.name == "KidActivities.kt" })
        val games = code(kids.single { it.name == "KidGames.kt" })
        // Where the spoken word is the answer (listen game, blend game, sight quiz, bubbles, spelling) the label leaves it out.
        assertEquals(3, Regex("""HearButton\([^\n]*isAnswer = true""").findAll(acts).count())
        assertEquals(2, Regex("""HearButton\([^\n]*isAnswer = true""").findAll(games).count())
        assertTrue("the label is built in one place", "hearLabel(text, slow, isAnswer)" in acts)
    }

    @Test fun theMemoryGridFitsTheScreenInsteadOfScrolling() {
        val games = code(kids.single { it.name == "KidGames.kt" })
        val memory = games.substring(games.indexOf("fun KidMemoryGame("), games.indexOf("fun KidBubbleGame("))
        assertTrue("memoryGrid sizes the cards", "memoryGrid(" in memory && "BoxWithConstraints" in memory)
        assertTrue("the memory game is not a scrolling grid any more", "LazyVerticalGrid" !in memory)
    }

    @Test fun theTabletAndSidewaysScreensAreAdapted() {
        val acts = code(kids.single { it.name == "KidActivities.kt" })
        // Word, phrase and story pages put the picture beside the text when the window is wide and short.
        assertEquals(3, Regex("""kidSplit\(maxWidth, maxHeight\)""").findAll(acts).count())
        assertEquals(3, Regex("""KidSplitRow\(""").findAll(acts).count() - 1)
        val parent = code(kids.single { it.name == "KidParent.kt" })
        assertTrue("the parent area keeps the reading width", ".centeredColumn()" in parent)
        val app = code(kids.single { it.name == "KidsApp.kt" })
        assertTrue("home tiles share the tablet height", "tablet = maxWidth >= 600.dp" in app)
        val profiles = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/screens/Profiles.kt").readText()
        val add = profiles.substring(profiles.indexOf("private fun AddProfileDialog("), profiles.indexOf("fun NewPinDialog("))
        assertTrue("the name field fills the dialog", Regex("""OutlinedTextField\(name,[^\n]*modifier = Modifier\.fillMaxWidth\(\)""").containsMatchIn(add))
        val onboarding = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/screens/Onboarding.kt").readText()
        val chips = Regex("""FilterChip\(""").findAll(onboarding).count()
        assertEquals("every onboarding chip is a 48 dp touch target", chips, Regex("""FilterChip\([^\n]*heightIn\(min = TOUCH_TARGET\)""").findAll(onboarding).count())
        val adaptive = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/Adaptive.kt").readText()
        assertTrue("Practice keeps the same width cap as the other tabs", "val PracticeMax = ReadingMax" in adaptive)
    }

    @Test fun theThreeAnswerGamesShakeOnAWrongPick() {
        val acts = code(kids.single { it.name == "KidActivities.kt" })
        assertEquals(3, Regex("""shakeOnWrong\(""").findAll(acts).count())
    }

    @Test fun theKidsThemeGivesItsTreeAContentColor() {
        val theme = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/theme/Theme.kt").readText()
        val kidsTheme = theme.substring(theme.indexOf("fun KidsTheme("))
        assertTrue("KidsTheme has no Surface", "Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground" in kidsTheme)
    }

    @Test fun kidsBarsUseSchemeRolesNotFixedKidColours() {
        val app = code(kids.single { it.name == "KidsApp.kt" })
        val parent = code(kids.single { it.name == "KidParent.kt" })
        assertTrue("the time bar fill", "background(MaterialTheme.colorScheme.tertiary)" in app)
        assertTrue("the week bars", "MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary" in parent)
        assertTrue("KidParent names a fixed Kid colour", Regex("""\bKid(Coral|Teal|Sun|Sky|Grape|Leaf)\b""").findAll(parent).none())
    }

    @Test fun theParentRouteChecksAFlagThatIsNotSaved() {
        val app = code(kids.single { it.name == "KidsApp.kt" })
        assertTrue("parentUnlocked must be plain remember", "var parentUnlocked by remember { mutableStateOf(false) }" in app)
        assertTrue("no saved state for the flag", "rememberSaveable" !in app)
        val route = app.substring(app.indexOf("composable(\"k/parent\")"))
        assertTrue("the route checks the flag and pops back", "if (parentUnlocked)" in route && "nav.popBackStack()" in route)
        assertTrue("the gate sets the flag", "onParentUnlocked(); go(\"k/parent\")" in app)
        assertTrue("the flag is cleared when the area closes", "onDispose { parentUnlocked = false }" in route)
    }

    @Test fun memoryItemsAreKeyedByRoundAndTheShakeAlwaysComesBackToZero() {
        val games = code(kids.single { it.name == "KidGames.kt" })
        assertTrue("memory cards are keyed by round and id", "key(\"\$round:\${c.id}\")" in games)
        val parts = code(kids.single { it.name == "KidParts.kt" })
        assertTrue("the shake snaps back in a finally block", Regex("""finally \{[^}]*snapTo\(0f\)""").containsMatchIn(parts.replace("\n", " ")))
    }

    @Test fun theParentGateAnswerFieldHasALabel() {
        val profiles = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/screens/Profiles.kt").readText()
        assertTrue("the sum field has no label", "label = { Text(\"Đáp án\") }" in profiles)
    }

    @Test fun profileNamesAreSyncedFromBothRootsAndTheTimeBarPicksItsIcon() {
        val ui = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui")
        assertTrue("App syncs names", "ProfileNameSync(services)" in File(ui, "App.kt").readText())
        assertTrue("KidsRoot syncs names", "ProfileNameSync(services)" in code(kids.single { it.name == "KidsRoot.kt" }))
        val app = code(kids.single { it.name == "KidsApp.kt" })
        assertTrue("the time bar icon follows the night scheme", "kidTimeIcon(night)" in app && "rememberKidNight(" in app)
        assertTrue("the bar speaks the minutes left", "contentDescription = text" in app)
    }
}
