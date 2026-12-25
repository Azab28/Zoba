package com.zoba.remote

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zoba.core.HostWay
import com.zoba.core.MacAddress
import com.zoba.home.FoundPc
import com.zoba.home.HomeNetwork
import com.zoba.home.PcFinder
import com.zoba.remote.data.HostLink
import com.zoba.remote.data.HostStore
import com.zoba.remote.data.Pc
import com.zoba.remote.data.PcStore
import com.zoba.remote.host.HostRemote
import com.zoba.remote.ui.scanPairingCode
import com.zoba.remote.unlock.Pairing
import com.zoba.remote.unlock.PcCheck
import com.zoba.remote.unlock.PcRemote
import com.zoba.remote.unlock.PcStatus
import com.zoba.remote.unlock.PowerAction
import com.zoba.remote.unlock.Step
import com.zoba.remote.widget.PcWidgets
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class Screen { HOME, EDIT, ADD, SETTINGS, WAKE_HELP, HOST, WIDGET, TILE, LOOK, ABOUT }

/** Behind the app's screens, and behind the small one that a widget opens. */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = PcStore(app)
    private val pairing = Pairing(app)
    private val hostStore = HostStore(app)
    private val hostRemote = HostRemote(app)

    /** How many things have been started. */
    private var runs = 0

    var pcs by mutableStateOf(store.loadAll())
        private set

    /** The computer on the screen, or null while there is none. */
    var pc by mutableStateOf(pcs.find { it.id == store.shown } ?: pcs.firstOrNull())
        private set

    private val screens = mutableStateListOf(firstScreen())
    val screen: Screen get() = screens.last()
    val canGoBack: Boolean get() = screens.size > 1

    /** What is running now, or null when nothing is. */
    var step by mutableStateOf<Step?>(null)
        private set

    /** How the last thing ended. */
    var outcome by mutableStateOf<Outcome?>(null)
        private set

    /** The computer's state, or null while it is not known yet. */
    var check by mutableStateOf<PcCheck?>(null)
        private set

    /** What the last search on the network found. */
    var found by mutableStateOf<List<FoundPc>>(emptyList())
        private set

    /** The phone at home that this one goes through, or null while there is none. */
    var host by mutableStateOf(hostStore.load())
        private set

    /** The ways that led to [host] when it was last asked, or null while that is not known. */
    var answering by mutableStateOf<Set<HostWay>?>(null)
        private set

    fun go(to: Screen) {
        screens += to
        outcome = null
        found = emptyList()
    }

    fun back() {
        if (!canGoBack) return
        screens.removeAt(screens.lastIndex)
        // It was about something on the page that is gone now.
        outcome = null
    }

    /** Puts a computer on the screen. Returns false when it is not here any more. */
    fun open(id: String?): Boolean {
        val wanted = pcs.find { it.id == id } ?: return false
        if (wanted.id == pc?.id) return true
        if (step != null) return false
        runs++
        pc = wanted
        check = null
        outcome = null
        return true
    }

    /** The same on the home screen, and from now on the app starts with it. */
    fun show(id: String) {
        if (!open(id)) return
        store.shown = id
        backToFirst()
    }

    /** Changes the computer on the screen, or adds one. */
    fun save(name: String, mac: MacAddress) {
        val known = if (screen == Screen.EDIT) pc else pcs.find { it.mac == mac }
        val saved = known?.copy(name = name, mac = mac) ?: Pc(PcStore.newId(), name, mac)
        store.save(saved)
        store.shown = saved.id
        goHome(saved.id)
    }

    fun unpair() {
        remote().unpair()
        goHome(pc?.id)
    }

    fun remove() {
        remote().remove()
        goHome(null)
    }

    fun wake() {
        val remote = remote()
        run(Step.WAKING) { remote.wake() }
    }

    fun unlock(wakeFirst: Boolean) {
        val remote = remote()
        run(Step.CONNECTING) {
            remote.unlock(wakeFirst) { step = it }.also {
                if (remote.isAway && (it == Outcome.UNLOCKED || it == Outcome.NOT_LOCKED)) openChosenApp()
            }
        }
    }

    /** Locks the computer, puts it to sleep or shuts it down. */
    fun tell(action: PowerAction) {
        val remote = remote()
        run(action.step) { remote.tell(action) { step = it } }
    }

    fun testSignal() {
        val remote = remote()
        run(Step.TESTING_SIGNAL) { remote.testSignal() }
    }

    /** Puts the computer to sleep or shuts it down, and tries to bring it back. */
    fun testWaking(off: PowerAction) {
        val remote = remote()
        run(Step.TESTING_SIGNAL) { remote.testWaking(off) { step = it } }
    }

    /** Looks for computers, so nobody has to type a network address. */
    fun search() = run(Step.SEARCHING) {
        Outcome.of {
            found = emptyList()
            val home = HomeNetwork.find(getApplication())
            found = PcFinder.findAll(home)
            if (found.isEmpty()) Outcome.NOTHING_FOUND else Outcome.FOUND
        }
    }

    /** Scans the code on the screen of a computer or a host and pairs with it. [activity] opens the scanner. */
    fun pair(activity: Context) = run(Step.SCANNING) {
        Outcome.of {
            val code = scanPairingCode(activity) { step = Step.DOWNLOADING_SCANNER } ?: return@of Outcome.CANCELLED
            step = Step.PAIRING
            pairing.pair(code)
        }.also {
            host = hostStore.load()
            if (it.isGood && it != Outcome.HOST_PAIRED) goHome(store.shown)
        }
    }

    fun checkHost() {
        if (host == null) return
        answering = null
        run(Step.REACHING_HOST) {
            val result = hostRemote.check()
            // It may have named a new way.
            host = hostStore.load()
            answering = hostRemote.answering()
            result
        }
    }

    /** One more address to try, which is up to the owner. */
    fun saveHostAddress(typed: String) {
        val known: HostLink = host ?: return
        hostStore.save(known.copy(typed = typed.trim()))
        host = hostStore.load()
        checkHost()
    }

    /** @param app the package name of what opens after an unlock from outside, or empty for nothing. */
    fun chooseApp(app: String) {
        val known: HostLink = host ?: return
        hostStore.save(known.copy(opens = app))
        host = hostStore.load()
    }

    fun removeHost() {
        hostRemote.remove()
        host = null
        outcome = null
    }

    fun askForFinger(ask: Boolean) {
        val pc = pc ?: return
        if (ask) {
            store.save(pc.copy(useFinger = true))
            reload()
        } else {
            val remote = remote()
            viewModelScope.launch {
                outcome = remote.stopAskingForFinger()
                reload()
            }
        }
    }

    fun failed(why: Outcome) {
        outcome = why
        PcWidgets.refresh(getApplication())
    }

    /** Keeps [check] up to date for as long as someone is looking. */
    suspend fun watch() = snapshotFlow { pc?.takeIf { it.link != null }?.id }.collectLatest { id ->
        while (id != null) {
            if (step == null) {
                val before = runs
                val now = PcRemote(getApplication(), id).check()
                // Whatever ran meanwhile knows better.
                if (before == runs) check = now
            }
            delay(WATCH_GAP_MS)
        }
    }

    private fun remote() = PcRemote(getApplication(), pc!!.id)

    /** From outside, an unlocked computer is only good for somebody who then sees its screen. */
    private fun openChosenApp() {
        val app = getApplication<Application>()
        val chosen = hostStore.load()?.opens?.ifEmpty { null } ?: return
        // Null when it is not on the phone any more.
        app.packageManager.getLaunchIntentForPackage(chosen)?.let(app::startActivity)
    }

    private fun run(first: Step, what: suspend () -> Outcome) {
        if (step != null) return
        runs++
        step = first
        outcome = null
        viewModelScope.launch {
            try {
                val result = what()
                when (result) {
                    Outcome.UNLOCKED -> check = (check ?: PcCheck(PcStatus.OPEN)).copy(status = PcStatus.OPEN)
                    Outcome.LOCKED -> check = check?.copy(status = PcStatus.LOCKED)
                    else -> {}
                }
                show(result)
            } finally {
                step = null
                reload()
            }
        }
    }

    private fun show(result: Outcome) {
        outcome = result
        // Good news about the computer gets old: it may be locked again soon. A problem stays until something is done,
        // and what a page was opened for stays with the page.
        if (result.isGood && screen == Screen.HOME) viewModelScope.launch {
            delay(GOOD_NEWS_MS)
            if (outcome == result && step == null) outcome = null
        }
    }

    private fun firstScreen() = if (pc == null) Screen.ADD else Screen.HOME

    private fun goHome(id: String?) {
        reload(id)
        outcome = null
        backToFirst()
    }

    private fun backToFirst() {
        screens.clear()
        screens += firstScreen()
    }

    private fun reload(id: String? = pc?.id) {
        val before = pc
        pcs = store.loadAll()
        pc = pcs.find { it.id == id } ?: pcs.firstOrNull()
        if (pc?.id != before?.id || pc?.link?.phoneId != before?.link?.phoneId) check = null
        PcWidgets.refresh(getApplication())
    }

    private companion object {
        const val WATCH_GAP_MS = 3_000L
        const val GOOD_NEWS_MS = 6_000L
    }
}
