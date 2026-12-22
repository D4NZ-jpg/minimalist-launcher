package dev.minimalist.launcher

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun app(n: String) = AppEntry(n, "pkg.${n.lowercase().replace(" ", "")}", "Main")
    /** Simple distinct glyphs standing in for real app icons. */
    private fun icon(kind: String): androidx.compose.ui.graphics.ImageBitmap {
        val b = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        c.drawColor(0xFFD8D8D8.toInt())   // icons now fill the whole circle, so give the fake ones a full-bleed background
        val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF202020.toInt() }
        val hole = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD8D8D8.toInt() }
        when (kind) {
            "Phone" -> { val p = android.graphics.Path().apply { moveTo(14f, 30f); quadTo(14f, 14f, 30f, 14f); lineTo(38f, 36f); lineTo(30f, 46f); quadTo(40f, 66f, 60f, 68f); lineTo(70f, 60f); lineTo(88f, 70f); quadTo(86f, 86f, 70f, 86f); quadTo(14f, 80f, 14f, 30f); close() }; c.drawPath(p, fill) }
            "Camera" -> { c.drawRoundRect(10f, 26f, 86f, 78f, 12f, 12f, fill); c.drawRect(32f, 16f, 56f, 28f, fill); c.drawCircle(48f, 52f, 16f, hole); c.drawCircle(48f, 52f, 9f, fill) }
            else -> { c.drawCircle(48f, 38f, 26f, fill); val p = android.graphics.Path().apply { moveTo(26f, 52f); lineTo(70f, 52f); lineTo(48f, 90f); close() }; c.drawPath(p, fill); c.drawCircle(48f, 38f, 10f, hole) }
        }
        return b.asImageBitmap()
    }

    private val all = listOf("Alarms", "Books", "Calculator", "Calendar", "Camera", "Clock", "Compass", "Contacts", "Files", "Maps", "Messages", "Music", "Notes", "Phone", "Photos", "Podcasts", "Recorder", "Stopwatch", "Tasks", "Timer", "Translate", "Videos", "Wallet", "Weather").map(::app)
    private val base = LauncherState(
        time = "10:43 AM", date = "Sunday, 22nd November", battery = 80, usage = "Today's Usage: 1h 34m",
        favourites = listOf("Messages", "Contacts", "Calendar", "Music", "Weather", "Compass", "Files").map(::app),
        dock = listOf("Phone", "Camera", "Maps").map { n -> app(n).also { it.icon = icon(n) } },
        folders = listOf(FolderUi("Money", listOf(app("Wallet"))), FolderUi("Tools", listOf(app("Timer"), app("Notes")))),
        homeFolders = listOf(FolderUi("Tools", listOf(app("Timer"), app("Notes")))),
        results = visibleApps(all, emptySet(), setOf(app("Wallet").key, app("Timer").key, app("Notes").key), false),
    )

    private fun shot(name: String, s: LauncherState, pick: Boolean = false) {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(s, LauncherActions()) } }
        if (pick) { rule.onNodeWithText("Apps and folders").performClick(); rule.onNodeWithText("Hide more apps…").performClick(); rule.waitForIdle() }
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    private fun shotDrag(name: String, s: LauncherState, frac: Float, startX: Float, wanderX: Float) {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(s, LauncherActions()) } }
        rule.onNodeWithTag("alphabet").performTouchInput {
            down(Offset(startX, height * 0.05f))
            moveTo(Offset(startX + wanderX, height * frac))   // finger slides down (and sideways), still held
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun dragMid() = shotDrag("drag_mid", base.copy(showDrawer = true), 0.45f, startX = 24f, wanderX = 0f)
    @Test fun dragLow() = shotDrag("drag_low", base.copy(showDrawer = true), 0.85f, startX = 24f, wanderX = 0f)
    @Test fun dragLeftStart() = shotDrag("drag_left_start", base.copy(showDrawer = true), 0.6f, startX = 2f, wanderX = 0f)
    @Test fun dragWander() = shotDrag("drag_wander", base.copy(showDrawer = true), 0.6f, startX = 24f, wanderX = -150f)

    private fun shotLongPress(name: String, s: LauncherState, text: String) {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(s, LauncherActions()) } }
        rule.onNodeWithText(text).performTouchInput { longClick() }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    /** While the app list opens or closes, home and the list are both on screen; afterwards only one is. */
    private fun checkTransition(opening: Boolean) {
        var drawer by mutableStateOf(!opening)
        rule.mainClock.autoAdvance = false
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(showDrawer = drawer, swipe = SwipeDir.Left), LauncherActions()) } }
        rule.mainClock.advanceTimeBy(1000)
        drawer = opening
        // Querying between frames lets the test clock apply the pending composition.
        repeat(8) { rule.mainClock.advanceTimeByFrame(); rule.onAllNodesWithText("Files").fetchSemanticsNodes() }
        // Mid-transition both screens are composed: "Files" is on home and in the list, "Search apps" only in the list.
        assertTrue(rule.onAllNodesWithText("Search apps").fetchSemanticsNodes().isNotEmpty())
        assertEquals(2, rule.onAllNodesWithText("Files").fetchSemanticsNodes().size)
        rule.mainClock.advanceTimeBy(1000)
        if (opening) assertEquals(1, rule.onAllNodesWithText("Files").fetchSemanticsNodes().size) else assertTrue(rule.onAllNodesWithText("Search apps").fetchSemanticsNodes().isEmpty())
    }

    /** Both screens move during the transition: home leaves while the list arrives, from opposite sides of rest. */
    @Test fun bothScreensMoveWhileOpening() {
        var drawer by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(showDrawer = drawer, swipe = SwipeDir.Left), LauncherActions()) } }
        rule.mainClock.advanceTimeBy(1000)
        val rest = rule.onNodeWithText("Files").fetchSemanticsNode().positionInRoot.x
        drawer = true
        repeat(8) { rule.mainClock.advanceTimeByFrame(); rule.onAllNodesWithText("Files").fetchSemanticsNodes() }
        val xs = rule.onAllNodesWithText("Files").fetchSemanticsNodes().map { it.positionInRoot.x }
        assertEquals(2, xs.size)
        assertTrue("home should have moved left of rest ($rest): $xs", xs.min() < rest - 20)
        assertTrue("list should still be right of rest ($rest): $xs", xs.max() > rest + 20)
    }

    /** Sets up LauncherContent whose open/closed state is driven by the swipe, like the real view model. */
    private fun followSetup(swipe: SwipeDir, startOpen: Boolean = false): (Boolean?) -> Boolean {
        var open by mutableStateOf(startOpen); var lastCall: Boolean? = null
        rule.mainClock.autoAdvance = false
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(showDrawer = open, swipe = swipe), LauncherActions(showDrawer = { open = it; lastCall = it })) } }
        rule.mainClock.advanceTimeBy(1000)
        return { if (it == null) lastCall ?: error("showDrawer was never called") else lastCall == it }
    }
    private fun filesXs() = rule.onAllNodesWithText("Files").fetchSemanticsNodes().map { it.positionInRoot.x }

    // ---- home screen gestures ----
    private fun gestureSetup(swipe: SwipeDir = SwipeDir.Up): MutableList<Gesture> {
        val ran = mutableListOf<Gesture>()
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(swipe = swipe), LauncherActions(runGesture = { ran += it })) } }
        return ran
    }

    @Test fun swipeDownRunsTheSwipeDownGesture() {
        val ran = gestureSetup()
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.5f, height * 0.3f), Offset(width * 0.5f, height * 0.6f), 200) }
        assertEquals(listOf(Gesture.SwipeDown), ran)
    }

    @Test fun swipeLeftAndRightAreGesturesWhenTheListOpensUpwards() {
        val ran = gestureSetup(SwipeDir.Up)
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.8f, height * 0.4f), Offset(width * 0.3f, height * 0.4f), 200) }
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.2f, height * 0.4f), Offset(width * 0.7f, height * 0.4f), 200) }
        assertEquals(listOf(Gesture.SwipeLeft, Gesture.SwipeRight), ran)
    }

    @Test fun theSwipeThatOpensTheListIsNotAGesture() {
        val ran = gestureSetup(SwipeDir.Left)
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.8f, height * 0.4f), Offset(width * 0.3f, height * 0.4f), 200) }
        assertEquals(emptyList<Gesture>(), ran)
    }

    @Test fun swipeDownStillWorksWhenTheListOpensSideways() {
        val ran = gestureSetup(SwipeDir.Left)
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.5f, height * 0.3f), Offset(width * 0.5f, height * 0.6f), 200) }
        assertEquals(listOf(Gesture.SwipeDown), ran)
    }

    @Test fun aTinyDragIsNotAGesture() {
        val ran = gestureSetup()
        rule.onRoot().performTouchInput { swipe(Offset(width * 0.5f, height * 0.4f), Offset(width * 0.5f, height * 0.4f + 20f), 200) }
        assertEquals(emptyList<Gesture>(), ran)
    }

    @Test fun doubleTapAndLongPressOnEmptySpaceAreGestures() {
        val ran = gestureSetup()
        rule.onRoot().performTouchInput { doubleClick(Offset(width * 0.5f, height * 0.62f)) }
        rule.onRoot().performTouchInput { longClick(Offset(width * 0.5f, height * 0.62f)) }
        assertEquals(listOf(Gesture.DoubleTap, Gesture.LongPress), ran)
    }

    @Test fun longPressOnARowOpensTheSheetNotTheEmptySpaceGesture() {
        val ran = gestureSetup()
        longPress("Calendar")
        assertTrue(ran.isEmpty())
        assertTrue(rule.onAllNodesWithText("Remove from home").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun choosingAnActionForAGesture() {
        var set: Pair<Gesture, GestureBinding>? = null
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(showSettings = true, gestures = Gesture.entries.associateWith { GestureBinding(GestureAction.None) }), LauncherActions(setGesture = { g, b -> set = g to b })) } }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Gestures").performClick()
        rule.onNodeWithText("Double tap").performClick()
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Toggle flashlight").performClick()
        assertEquals(Gesture.DoubleTap to GestureBinding(GestureAction.Flashlight), set)
    }

    @Test fun choosingAnAppForAGesture() {
        var set: Pair<Gesture, GestureBinding>? = null
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(showSettings = true, allApps = all, gestures = Gesture.entries.associateWith { GestureBinding(GestureAction.None) }), LauncherActions(setGesture = { g, b -> set = g to b })) } }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Gestures").performClick()
        rule.onNodeWithText("Swipe left").performClick()
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Open an app").performClick()
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("Camera").performClick()
        assertEquals(Gesture.SwipeLeft to GestureBinding(GestureAction.LaunchApp, app("Camera").key), set)
    }

    @Test fun tappingClockRunsTheAppChosenInGestures() {
        var state by mutableStateOf(base.copy(showSettings = true, allApps = all))
        val ran = mutableListOf<Gesture>()
        val actions = LauncherActions(
            setGesture = { g, b -> state = state.copy(gestures = state.gestures + (g to b)) },
            runGesture = { ran += it }
        )
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(state, actions) } }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Gestures").performClick()
        rule.onNodeWithText("Tap clock").performClick()
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Open an app").performClick()
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("Clock").performClick()
        assertEquals(GestureBinding(GestureAction.LaunchApp, app("Clock").key), state.gestures[Gesture.TapClock])

        state = state.copy(showSettings = false)
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText(base.time).performTouchInput { click() }
        assertEquals(listOf(Gesture.TapClock), ran)
    }

    @Test fun unassignedClockKeepsEmptySpaceGestures() {
        val ran = gestureSetup()
        rule.onNodeWithText(base.time).performTouchInput { click() }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText(base.time).performTouchInput { longClick() }
        assertEquals(listOf(Gesture.LongPress), ran)
    }

    @Test fun gestureSettingsScreenshot() = foldShot("gestures_settings", base.copy(showSettings = true, accessibilityOn = false,
        gestures = Gesture.entries.associateWith { when (it) { Gesture.SwipeDown -> GestureBinding(GestureAction.Notifications); Gesture.LongPress -> GestureBinding(GestureAction.LauncherSettings); Gesture.DoubleTap -> GestureBinding(GestureAction.LockScreen); Gesture.SwipeLeft -> GestureBinding(GestureAction.LaunchApp, app("Camera").key); else -> GestureBinding(GestureAction.None) } },
        allApps = all)) { rule.onNodeWithText("Gestures").performClick() }
    @Test fun gestureChooserScreenshot() = foldShot("gestures_chooser", base.copy(showSettings = true, gestures = Gesture.entries.associateWith { GestureBinding(GestureAction.None) })) { rule.onNodeWithText("Gestures").performClick(); rule.onNodeWithText("Double tap").performClick() }

    @Test fun layersFollowTheFingerAndBothMove() {
        val called = followSetup(SwipeDir.Left)
        val rest = filesXs().single()
        val w = rule.onRoot().fetchSemanticsNode().size.width
        rule.onRoot().performTouchInput {
            down(Offset(width * 0.8f, height * 0.5f)); advanceEventTime(16); moveBy(Offset(-4f, 0f))
            repeat(8) { advanceEventTime(30); moveBy(Offset(-w * 0.05f, 0f)) }
        }
        rule.mainClock.advanceTimeByFrame(); filesXs()
        val xs = filesXs()
        assertEquals("home and list are both on screen while the finger is down", 2, xs.size)
        // ~0.4 of the screen: home has left by about 0.4w, the list still has about 0.6w to arrive.
        assertTrue("home moved left: $xs vs $rest", xs.min() < rest - w * 0.3f && xs.min() > rest - w * 0.5f)
        assertTrue("list still approaching: $xs vs $rest", xs.max() > rest + w * 0.5f && xs.max() < rest + w * 0.7f)
        rule.onRoot().performTouchInput { up() }
    }

    @Test fun followMidDragScreenshot() {
        followSetup(SwipeDir.Left)
        val w = rule.onRoot().fetchSemanticsNode().size.width
        rule.onRoot().performTouchInput {
            down(Offset(width * 0.85f, height * 0.5f)); advanceEventTime(16); moveBy(Offset(-4f, 0f))
            repeat(8) { advanceEventTime(30); moveBy(Offset(-w * 0.055f, 0f)) }
        }
        rule.mainClock.advanceTimeByFrame(); filesXs()
        rule.onRoot().captureRoboImage("build/screenshots/follow_mid.png")
        rule.onRoot().performTouchInput { up() }
    }

    @Test fun releasingBeforeHalfwaySettlesBackToHome() {
        val called = followSetup(SwipeDir.Left)
        val w = rule.onRoot().fetchSemanticsNode().size.width
        rule.onRoot().performTouchInput {
            down(Offset(width * 0.8f, height * 0.5f)); advanceEventTime(16); moveBy(Offset(-4f, 0f))
            repeat(10) { advanceEventTime(100); moveBy(Offset(-w * 0.025f, 0f)) }
            advanceEventTime(300); up()
        }
        rule.mainClock.advanceTimeBy(1500); filesXs()
        assertTrue("showDrawer(false) after a short slow drag", called(false))
        assertEquals(1, filesXs().size)
    }

    @Test fun draggingPastHalfwayOpensTheList() {
        val called = followSetup(SwipeDir.Left)
        val w = rule.onRoot().fetchSemanticsNode().size.width
        rule.onRoot().performTouchInput {
            down(Offset(width * 0.9f, height * 0.5f)); advanceEventTime(16); moveBy(Offset(-4f, 0f))
            repeat(13) { advanceEventTime(100); moveBy(Offset(-w * 0.05f, 0f)) }
            advanceEventTime(300); up()
        }
        rule.mainClock.advanceTimeBy(1500); filesXs()
        assertTrue(called(true))
        assertTrue("home no longer composed once the list has arrived", rule.onAllNodesWithText("Sunday, 22nd November").fetchSemanticsNodes().isEmpty())
    }

    @Test fun aQuickFlickOpensEvenFromAShortDistance() {
        val called = followSetup(SwipeDir.Left)
        val w = rule.onRoot().fetchSemanticsNode().size.width
        rule.onRoot().performTouchInput {
            down(Offset(width * 0.8f, height * 0.5f)); advanceEventTime(8); moveBy(Offset(-4f, 0f))
            repeat(8) { advanceEventTime(8); moveBy(Offset(-w * 0.03f, 0f)) }
            up()
        }
        rule.mainClock.advanceTimeBy(1500); filesXs()
        assertTrue("a fast flick should complete the open", called(true))
    }

    @Test fun draggingBackClosesAnOpenList() {
        val called = followSetup(SwipeDir.Left, startOpen = true)
        val w = rule.onRoot().fetchSemanticsNode().size.width
        rule.onRoot().performTouchInput {
            down(Offset(width * 0.2f, height * 0.5f)); advanceEventTime(16); moveBy(Offset(4f, 0f))
            repeat(14) { advanceEventTime(100); moveBy(Offset(w * 0.05f, 0f)) }
            advanceEventTime(300); up()
        }
        rule.mainClock.advanceTimeBy(1500); filesXs()
        assertTrue(called(false))
        assertTrue(rule.onAllNodesWithText("Sunday, 22nd November").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun openingAnimatesBetweenHomeAndList() = checkTransition(true)
    @Test fun closingAnimatesBetweenListAndHome() = checkTransition(false)

    /** Distance between the tops of two neighbouring rows (the row pitch, including padding). */
    private fun pitch(a: String, b: String) = rule.onNodeWithText(b).fetchSemanticsNode().positionInRoot.y - rule.onNodeWithText(a).fetchSemanticsNode().positionInRoot.y

    @Test fun dragReordersHomeRows() {
        var moved: Pair<String, Int>? = null
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base, LauncherActions(moveFavourite = { a, d -> moved = a.label to d })) } }
        val h = pitch("Messages", "Contacts")
        rule.onNodeWithText("Messages").performTouchInput { down(center); advanceEventTime(700); moveBy(Offset(0f, 2f)); moveBy(Offset(0f, h * 2.2f)); up() }
        assertEquals("Messages" to 2, moved)
    }

    @Test fun dragUpwardsMovesBackwards() {
        var moved: Pair<String, Int>? = null
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base, LauncherActions(moveFavourite = { a, d -> moved = a.label to d })) } }
        val h = pitch("Music", "Weather")
        rule.onNodeWithText("Music").performTouchInput { down(center); advanceEventTime(700); moveBy(Offset(0f, -2f)); moveBy(Offset(0f, -h * 1.1f)); up() }
        assertEquals("Music" to -1, moved)
    }

    @Test fun tapLaunchesAndLongPressWithoutMovingOpensSheet() {
        var launched: String? = null
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base, LauncherActions(launch = { launched = it.label })) } }
        rule.onNodeWithText("Calendar").performClick()
        assertEquals("Calendar", launched)
        rule.onNodeWithText("Calendar").performTouchInput { down(center); advanceEventTime(700); up() }
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Remove from home").fetchSemanticsNodes().isNotEmpty())
        assertEquals("Calendar", launched)   // releasing a long-press must not also launch the app
    }

    @Test fun dragMidScreenshot() {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base, LauncherActions()) } }
        val h = pitch("Music", "Weather")
        rule.onNodeWithText("Music").performTouchInput { down(center); advanceEventTime(700); moveBy(Offset(0f, 2f)); moveBy(Offset(0f, h * 2.1f)) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screenshots/drag_row.png")
    }

    /** Screens for the folder flow: runs [steps] on the composed UI, then captures. */
    private fun foldShot(name: String, s: LauncherState, steps: () -> Unit = {}) {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(s, LauncherActions()) } }
        steps()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }
    private fun longPress(text: String) { rule.onNodeWithText(text).performTouchInput { down(center); advanceEventTime(700); up() }; rule.waitForIdle() }
    private val inDrawer get() = base.copy(showDrawer = true)

    @Test fun foldAppSheet() = foldShot("fold_app_sheet", inDrawer) { rule.onNodeWithText("Money").performClick(); longPress("Wallet") }
    @Test fun foldNewFolder() = foldShot("fold_new_folder", inDrawer) { rule.onNodeWithText("Money").performClick(); longPress("Wallet"); rule.onNodeWithText("+ New folder").performClick() }
    @Test fun foldFolderSheet() = foldShot("fold_folder_sheet", inDrawer) { longPress("Money") }
    @Test fun foldDrawerExpanded() = foldShot("fold_drawer_expanded", inDrawer) { rule.onNodeWithText("Money").performClick(); rule.onNodeWithText("Tools").performClick() }
    @Test fun foldHomeExpanded() = foldShot("fold_home_expanded", base) { rule.onNodeWithText("Tools").performClick() }
    @Test fun homePromptShowsAndCanBeDismissed() {
        var set = 0; var dismissed = 0
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(isDefaultHome = false, showHomePrompt = true), LauncherActions(openDefaultLauncher = { set++ }, dismissHomePrompt = { dismissed++ })) } }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Set as home app").performClick()
        rule.onNodeWithText("Not now").performClick()
        assertEquals(1, set); assertEquals(1, dismissed)
    }
    @Test fun homePromptScreenshot() = foldShot("home_prompt", base.copy(isDefaultHome = false, showHomePrompt = true))
    @Test fun settingsNotDefault() = foldShot("settings_not_default", base.copy(showSettings = true, isDefaultHome = false))

    @Test fun sideStripHasFolderShortcut() = foldShot("fold_strip", inDrawer)
    @Test fun foldPicker() = foldShot("fold_picker", inDrawer.copy(allApps = all)) { longPress("Money"); rule.onNodeWithText("Add apps…").performClick() }
    @Test fun foldEmptyFolder() = foldShot("fold_empty", inDrawer.copy(folders = base.folders + FolderUi("Games", emptyList()))) { rule.onNodeWithText("Games").performClick() }

    @Test fun settingsSubmenus() {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base.copy(showSettings = true), LauncherActions()) } }
        rule.mainClock.advanceTimeBy(600)
        for (label in listOf("Display", "Apps and folders", "Gestures", "Permissions", "Home app")) assertTrue(label, rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty())
        // The detail rows live inside their page, not on the main list.
        assertTrue(rule.onAllNodesWithText("24-hour clock").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText("Display").performClick(); rule.mainClock.advanceTimeBy(300)
        assertTrue(rule.onAllNodesWithText("24-hour clock").fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Apps and folders").fetchSemanticsNodes().isEmpty())
    }
    @Test fun settingsDisplayPageScreenshot() = foldShot("settings_display", base.copy(showSettings = true)) { rule.onNodeWithText("Display").performClick() }
    @Test fun settingsAppsPageScreenshot() = foldShot("settings_apps", base.copy(showSettings = true, hiddenApps = listOf(app("Timer")))) { rule.onNodeWithText("Apps and folders").performClick() }

    @Test fun renamingAnApp() {
        var renamed: Pair<String, String?>? = null
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base, LauncherActions(renameApp = { a, n -> renamed = a.label to n })) } }
        rule.mainClock.advanceTimeBy(300)
        longPress("Calendar")
        rule.mainClock.advanceTimeBy(600)
        assertTrue("no input box until asked", rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText("Rename app").performClick()
        rule.mainClock.advanceTimeBy(600)
        rule.onNode(hasSetTextAction()).performTextReplacement("Dates")
        rule.onNodeWithText("Save").performClick()
        assertEquals("Calendar" to "Dates", renamed)
    }
    @Test fun theRenameSheetRisesAboveTheKeyboard() {
        var view: android.view.View? = null
        rule.setContent { view = androidx.compose.ui.platform.LocalView.current; MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(base, LauncherActions()) } }
        rule.mainClock.advanceTimeBy(300)
        longPress("Calendar")
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithText("Rename app").performClick()
        rule.mainClock.advanceTimeBy(600)
        val before = rule.onNodeWithText("Save").fetchSemanticsNode().boundsInRoot.bottom
        val keyboard = androidx.core.graphics.Insets.of(0, 0, 0, 800)
        val insets = androidx.core.view.WindowInsetsCompat.Builder().setInsets(androidx.core.view.WindowInsetsCompat.Type.ime(), keyboard).setVisible(androidx.core.view.WindowInsetsCompat.Type.ime(), true).build()
        rule.runOnUiThread { androidx.core.view.ViewCompat.dispatchApplyWindowInsets(view!!, insets) }
        rule.mainClock.advanceTimeBy(600)
        val after = rule.onNodeWithText("Save").fetchSemanticsNode().boundsInRoot.bottom
        assertTrue("the Save button should move up by about the keyboard height: $before -> $after", before - after > 700f)
    }

    @Test fun onlyOneFolderIsOpenAtATime() {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { LauncherContent(inDrawer, LauncherActions()) } }
        fun shown(app: String) = rule.onAllNodesWithText(app).fetchSemanticsNodes().isNotEmpty()
        rule.onNodeWithText("Money").performClick()
        assertTrue(shown("Wallet")); assertTrue(!shown("Timer"))
        rule.onNodeWithText("Tools").performClick()
        assertTrue("opening Tools closes Money", !shown("Wallet")); assertTrue(shown("Timer"))
        rule.onNodeWithText("Tools").performClick()
        assertTrue("tapping the open folder closes it", !shown("Timer") && !shown("Wallet"))
    }

    @Test fun renameRowScreenshot() = foldShot("rename_row", inDrawer) { longPress("Camera") }
    @Test fun renameScreenshot() = foldShot("rename", inDrawer) { longPress("Camera"); rule.onNodeWithText("Rename app").performClick() }

    @Test fun sheetApp() = shotLongPress("sheet_app", base, "Calendar")
    @Test fun sheetFolder() = shotLongPress("sheet_folder", base.copy(showDrawer = true), "Money")

    @Test fun home() = shot("home", base)
    @Test fun homeSmall() = shot("home_small", base.copy(textSize = TextSize.Small))
    @Test fun homeLarge() = shot("home_large", base.copy(textSize = TextSize.Large))
    @Test fun homeSwipeLeft() = shot("home_swipe_left", base.copy(swipe = SwipeDir.Left))
    @Test fun drawer() = shot("drawer", base.copy(showDrawer = true))
    @Test fun search() = shot("search", base.copy(showDrawer = true, query = "s", results = all.filter { it.label.contains("s", true) }))
    @Test fun settings() = shot("settings", base.copy(showSettings = true, usageGranted = false, hiddenApps = listOf(app("Timer"))))
    @Test fun hidePicker() = shot("hide_picker", base.copy(showSettings = true, allApps = all, hiddenKeys = setOf(app("Timer").key)), pick = true)
}
