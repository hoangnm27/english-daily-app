package com.hoangnm27.englishdaily.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GrammarRulesTest {
    // ---- (a) weekday ----

    @Test fun inOrAtBeforeAWeekdayBecomesOn() {
        assertEquals("We meet on Friday.", GrammarRules.weekdayPreposition("We meet in Friday."))
        assertEquals("On Monday we start early.", GrammarRules.weekdayPreposition("At Monday we start early."))
        assertEquals("I swim on Sundays.", GrammarRules.weekdayPreposition("I swim in Sundays."))
        assertEquals("We meet on friday morning.", GrammarRules.weekdayPreposition("We meet at friday morning."))
    }

    @Test fun weekdayRuleLeavesCorrectUseAlone() {
        listOf(
            "We meet on Friday.", "See you on Monday!", "I work from Monday to Friday.", "She was at Monday's meeting.",
            "He studies at Sunday School.", "We eat out in the evening.", "I was born in May.", "It is closed at the weekend.",
        ).forEach { assertNull(GrammarRules.weekdayPreposition(it), it) }
    }

    // ---- (b) clock ----

    @Test fun inOrOnBeforeAClockTimeBecomesAt() {
        assertEquals("I get up at 6 am.", GrammarRules.clockPreposition("I get up in 6 am."))
        assertEquals("The class starts at 10 o'clock.", GrammarRules.clockPreposition("The class starts on 10 o'clock."))
        assertEquals("We eat at 7pm.", GrammarRules.clockPreposition("We eat in 7pm."))
        assertEquals("Call me at 9:30 tomorrow.", GrammarRules.clockPreposition("Call me on 9:30 tomorrow."))
        assertEquals("At 8 o'clock I leave.", GrammarRules.clockPreposition("In 8 o'clock I leave."))
    }

    @Test fun clockRuleLeavesDurationsAndDatesAlone() {
        listOf(
            "I will be back in 5 minutes.", "It ends in 2:30 hours.", "The film is on 5 May.", "We meet at 9 am.", "I live in room 12.",
            "He finished in 2 hours.", "The bus is on time.", "I arrived on 10 June.",
        ).forEach { assertNull(GrammarRules.clockPreposition(it), it) }
    }

    // ---- (c) fronted adverb ----

    @Test fun alwaysOrNeverBeforeTheSubjectMovesBehindIt() {
        assertEquals("I always check my phone.", GrammarRules.frontedAdverb("Always I check my phone."))
        assertEquals("I never eat fish for breakfast.", GrammarRules.frontedAdverb("Never I eat fish for breakfast."))
        assertEquals("He is never late for class.", GrammarRules.frontedAdverb("Never he is late for class."))
        assertEquals("She can always help us.", GrammarRules.frontedAdverb("Always she can help us."))
        assertEquals("We always drink tea, and she drinks coffee.", GrammarRules.frontedAdverb("Always we drink tea, and she drinks coffee."))
    }

    @Test fun frontedRuleLeavesCorrectOpeningsAlone() {
        listOf(
            "Sometimes I walk to work.", "Usually I take the bus.", "Often we eat out.", "Always check the date.", "Never give your password to anyone.",
            "Always, I say thank you.", "Never have I seen it.", "Always I have a pen with me.", "Never I don't go.", "Always and everywhere.",
            "Always remember to save.", "I always check my phone.",
        ).forEach { assertNull(GrammarRules.frontedAdverb(it), it) }
    }

    // ---- (d) adverb position ----

    @Test fun anAdverbAfterTheMainVerbMovesBeforeIt() {
        assertEquals("I always go to work by bus.", GrammarRules.adverbPosition("I go always to work by bus."))
        assertEquals("She usually eats lunch early.", GrammarRules.adverbPosition("She eats usually lunch early."))
        assertEquals("We often visit my aunt on Sunday.", GrammarRules.adverbPosition("We visit often my aunt on Sunday."))
        assertEquals("They never drink coffee at night.", GrammarRules.adverbPosition("They drink never coffee at night."))
        assertEquals("Today, I always walk home.", GrammarRules.adverbPosition("Today, I walk always home."))
    }

    @Test fun anAdverbBeforeBeStaysAfterBe() {
        assertEquals("He is always late for work.", GrammarRules.adverbPosition("He always is late for work."))
        assertEquals("I am never tired on Friday.", GrammarRules.adverbPosition("I never am tired on Friday."))
        assertEquals("They are often busy, but I am free.", GrammarRules.adverbPosition("They often are busy, but I am free."))
    }

    @Test fun adverbRuleLeavesCorrectOrderAlone() {
        listOf(
            "I always go to work by bus.", "She is always late.", "I go to work by bus always.", "I have never been there.", "He can often help.",
            "I don't always eat lunch.", "I sometimes go there.", "I go sometimes to the park.", "Yes, he always is.", "Do you go often to the cinema?",
            "How often do you eat out?", "I never go.", "We often go.", "Thank you always for your help.", "They said that never again.",
            "I'm always late.", "I will never forget it.", "You really often win.", "I go often.", "Tell him always to wait.",
            "I almost never eat with chopsticks.", "We really never go out.", "I quickly always forget it.", "They hardly ever call us.",
        ).forEach { assertNull(GrammarRules.adverbPosition(it), it) }
    }

    // ---- (e) meals ----

    @Test fun theBeforeAMealIsDroppedAfterHaveOrEat() {
        assertEquals("I have lunch at noon.", GrammarRules.mealArticle("I have the lunch at noon."))
        assertEquals("They ate dinner together.", GrammarRules.mealArticle("They ate the dinner together."))
        assertEquals("We usually have breakfast.", GrammarRules.mealArticle("We usually have the breakfast."))
        assertEquals("Do you eat breakfast?", GrammarRules.mealArticle("Do you eat the breakfast?"))
        assertEquals("She has dinner with us.", GrammarRules.mealArticle("She has the dinner with us."))
    }

    @Test fun mealRuleLeavesAParticularMealAlone() {
        listOf(
            "I ate the breakfast you made.", "We liked the dinner a lot.", "Please check the lunch menu.", "I have the lunch box.",
            "They enjoyed the dinner party.", "Where is the lunch?", "We have lunch at noon.", "He eats the breakfast that she cooked.",
        ).forEach { assertNull(GrammarRules.mealArticle(it), it) }
    }

    // ---- all together ----

    @Test fun fixReturnsTheCorrectedSentenceOrNull() {
        assertEquals("We meet on Friday at 6 pm.", GrammarRules.fix("We meet in Friday at 6 pm."))
        assertEquals("I always eat lunch on Monday.", GrammarRules.fix("Always I eat the lunch in Monday."))
        assertNull(GrammarRules.fix("We meet on Friday at 6 pm."))
        assertNull(GrammarRules.fix(""))
        assertNull(GrammarRules.fix("   "))
        assertNull(GrammarRules.fix("My sister go to school."))
    }
}
