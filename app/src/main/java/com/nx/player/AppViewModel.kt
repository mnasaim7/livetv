package com.nx.player

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface Screen {
    data object Splash : Screen
    data object Accounts : Screen
    data object AddAccount : Screen
    data object Main : Screen
    data class Category(val kind: Kind, val catId: String, val search: Boolean = false) : Screen
    data class MovieDetail(val stream: Stream) : Screen
    data class SeriesDetail(val stream: Stream) : Screen
    data object Settings : Screen
}

enum class Tab { HOME, MOVIES, SERIES, LIVE }
enum class SortMode(val label: String) { DEFAULT("Default order"), AZ("Name A–Z"), ZA("Name Z–A"), NEWEST("Recently added") }

const val CAT_ALL = "__all"
const val CAT_FAV = "__fav"
const val CAT_RECENT = "__recent"
const val CAT_UNCAT = "__uncat"

data class PlayItem(
    val title: String,
    val url: String,
    val kind: Kind,
    val resumeKey: String?,
    val streamId: String,
    val icon: String,
    val stream: Stream?,
)

/** Player ko list dene ke liye (Intent mein bari list nahi bhej sakte). */
object Playback {
    var items: List<PlayItem> = emptyList()
    var index: Int = 0
    var account: Account? = null
}

data class AppVersion(val code: Int, val name: String, val apkUrl: String, val message: String)

/** Ek qism (live/movies/series) ka poora data. */
class KindData(val all: List<Stream>, val categories: List<Category>) {
    val byCat: Map<String, List<Stream>> = all.groupBy { it.categoryId }
    private val catIds = categories.map { it.id }.toHashSet()
    val uncategorized: List<Stream> = all.filter { it.categoryId !in catIds }
    val newest: List<Stream> by lazy { all.sortedByDescending { it.added } }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val store = Store(app)

    // ---------- Navigation ----------
    val backStack = mutableStateListOf<Screen>()
    val screen: Screen get() = backStack.lastOrNull() ?: Screen.Splash
    var tab by mutableStateOf(Tab.HOME)

    fun go(s: Screen) { backStack.add(s) }
    fun back(): Boolean {
        if (screen == Screen.Main && tab != Tab.HOME) { tab = Tab.HOME; return true }
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }
    private fun reset(s: Screen) { backStack.clear(); backStack.add(s) }

    // ---------- Account ----------
    var accounts by mutableStateOf(store.accounts())
        private set
    var account by mutableStateOf<Account?>(null)
        private set
    var userInfo by mutableStateOf<UserInfo?>(null)
        private set
    var loggingIn by mutableStateOf(false)
        private set
    var loginError by mutableStateOf<String?>(null)
    var update by mutableStateOf<AppVersion?>(null)
    var sort by mutableStateOf(SortMode.DEFAULT)

    private var api: Xtream? = null

    fun login(acc: Account, auto: Boolean = false) {
        if (loggingIn) return
        loggingIn = true
        loginError = null
        viewModelScope.launch {
            val x = Xtream(acc)
            val res = withContext(Dispatchers.IO) { runCatching { x.login() } }
            loggingIn = false
            res.onSuccess { info ->
                if (account?.key != acc.key) clearData()
                api = x
                account = acc
                userInfo = info
                store.saveAccount(acc)
                accounts = store.accounts()
                refreshFavs()
                tab = Tab.HOME
                reset(Screen.Main)
                ensure(Kind.MOVIE); ensure(Kind.SERIES); ensure(Kind.LIVE)
            }.onFailure { e ->
                if (auto) {
                    // Internet na ho to bhi purana (cache) data chal jaye
                    api = x
                    account = acc
                    refreshFavs()
                    loginError = e.message
                    reset(Screen.Main)
                    ensure(Kind.MOVIE); ensure(Kind.SERIES); ensure(Kind.LIVE)
                } else {
                    loginError = e.message ?: "Sign in failed"
                }
            }
        }
    }

    fun logout() {
        store.setCurrent(null)
        account = null
        userInfo = null
        api = null
        clearData()
        reset(if (accounts.isEmpty()) Screen.AddAccount else Screen.Accounts)
    }

    fun deleteAccount(acc: Account) {
        store.deleteAccount(acc)
        accounts = store.accounts()
        if (accounts.isEmpty()) reset(Screen.AddAccount)
    }

    // ---------- Data ----------
    val data = mutableStateMapOf<Kind, KindData>()
    val loading = mutableStateMapOf<Kind, Boolean>()
    val errors = mutableStateMapOf<Kind, String>()
    var favorites by mutableStateOf<List<Stream>>(emptyList())
        private set
    var recent by mutableStateOf<List<Stream>>(emptyList())
        private set

    private fun clearData() {
        data.clear(); loading.clear(); errors.clear()
        liveNow = emptyList(); liveNowFor = null
        movieInfo = null; seriesInfo = null
    }

    private fun refreshFavs() {
        val a = account ?: return
        favorites = store.favorites(a)
        recent = store.recent(a)
    }

    fun isFavorite(s: Stream) = favorites.any { it.favKey == s.favKey }

    fun toggleFavorite(s: Stream) {
        val a = account ?: return
        store.toggleFavorite(a, s)
        refreshFavs()
    }

    fun clearHistory() {
        val a = account ?: return
        store.clearHistory(a)
        refreshFavs()
        resumeTick++
    }

    private fun catsKey(acc: Account, kind: Kind) = "${acc.key.hashCode()}_${kind}_cats"

    /**
     * Data load karo: pehle phone ka cache (foran), phir agar purana ho (12 ghante) ya
     * force ho to server se naya.
     */
    fun ensure(kind: Kind, force: Boolean = false) {
        val acc = account ?: return
        if (loading[kind] == true) return
        if (!force && data[kind] != null) return
        loading[kind] = true
        errors.remove(kind)
        viewModelScope.launch {
            // 1) Cache
            if (!force && data[kind] == null) {
                val cached = withContext(Dispatchers.IO) {
                    val list = store.readStreams(acc, kind)
                    val cats = store.cache(catsKey(acc, kind))?.let { runCatching { Store.catsFromJson(it) }.getOrNull() }
                    if (list != null && cats != null) KindData(list, cats) else null
                }
                if (cached != null && account?.key == acc.key) {
                    data[kind] = cached
                    if (kind == Kind.LIVE && liveNowFor == null) shuffleLiveNow()
                }
            }
            // 2) Server (agar cache nahi, purana, ya force)
            val stale = store.streamsAgeMs(acc, kind) > 12 * 3600_000L
            val x = api
            if (x != null && (force || data[kind] == null || stale)) {
                val r = withContext(Dispatchers.IO) {
                    runCatching {
                        val cats = when (kind) {
                            Kind.LIVE -> x.liveCategories()
                            Kind.MOVIE -> x.vodCategories()
                            Kind.SERIES -> x.seriesCategories()
                        }
                        val list = x.fetchAll(kind)
                        store.writeStreams(acc, kind, list)
                        store.putCache(catsKey(acc, kind), Store.catsToJson(cats))
                        KindData(list, cats)
                    }
                }
                if (account?.key == acc.key) {
                    r.onSuccess {
                        data[kind] = it
                        if (kind == Kind.LIVE && (liveNowFor == null || liveNow.isEmpty())) shuffleLiveNow()
                    }
                        .onFailure { if (data[kind] == null) errors[kind] = it.message ?: "Could not load content" }
                }
            }
            loading[kind] = false
        }
    }

    // ---------- Live Now (har dafa naye, mixed channels) ----------
    var liveNow by mutableStateOf<List<Pair<Stream, String>>>(emptyList())
        private set
    private var liveNowFor: KindData? = null

    private val liveGroups = listOf(
        listOf("sport", "football", "cricket", "soccer", "nba", "ufc", "wwe", "f1"),
        listOf("movie", "cinema", "film", "box office"),
        listOf("news"),
        listOf("kid", "cartoon", "child", "junior"),
        listOf("music", "song"),
        listOf("entertain", "drama", "series", "general"),
        listOf("doc", "nature", "discovery", "history"),
    )

    private fun goodChannel(s: Stream): Boolean {
        val n = s.name.trim()
        if (n.length < 2) return false
        if (n.first() in "#-=*•~_|★") return false
        return n.count { it.isLetterOrDigit() } >= 2
    }

    fun shuffleLiveNow() {
        val d = data[Kind.LIVE] ?: return
        liveNowFor = d
        val rnd = kotlin.random.Random(System.nanoTime())
        val catName = d.categories.associate { it.id to it.name }
        val picks = mutableListOf<Pair<Stream, String>>()
        val used = HashSet<String>()
        for (keys in liveGroups) {
            val cats = d.categories.filter { c -> keys.any { k -> c.name.contains(k, ignoreCase = true) } }
            if (cats.isEmpty()) continue
            val pool = cats.flatMap { d.byCat[it.id] ?: emptyList() }.filter { goodChannel(it) }
            val withLogo = pool.filter { it.icon.isNotBlank() }.ifEmpty { pool }
            withLogo.shuffled(rnd).take(3).forEach {
                if (used.add(it.id)) picks.add(it to (catName[it.categoryId] ?: ""))
            }
        }
        if (picks.size < 12) {
            d.all.filter { goodChannel(it) && it.icon.isNotBlank() && it.id !in used }
                .shuffled(rnd).take(14 - picks.size)
                .forEach { used.add(it.id); picks.add(it to (catName[it.categoryId] ?: "")) }
        }
        liveNow = picks.shuffled(rnd).take(16)
    }

    fun refreshAll() {
        Kind.entries.forEach { ensure(it, force = true) }
    }

    fun categoryName(kind: Kind, cat: String): String = when (cat) {
        CAT_ALL -> "All"
        CAT_FAV -> "Favorites"
        CAT_RECENT -> "Recently watched"
        CAT_UNCAT -> "Other"
        else -> data[kind]?.categories?.firstOrNull { it.id == cat }?.name ?: "Category"
    }

    /** Category ke items (sort ke saath). null = abhi load ho raha hai. */
    fun itemsFor(kind: Kind, cat: String): List<Stream>? {
        val d = data[kind]
        val list = when (cat) {
            CAT_FAV -> favorites.filter { it.kind == kind }
            CAT_RECENT -> recent.filter { it.kind == kind }
            CAT_ALL -> d?.all ?: return null
            CAT_UNCAT -> d?.uncategorized ?: return null
            else -> d?.byCat?.get(cat) ?: if (d == null) return null else emptyList()
        }
        return sorted(list)
    }

    fun sorted(list: List<Stream>): List<Stream> = when (sort) {
        SortMode.DEFAULT -> list
        SortMode.AZ -> list.sortedBy { it.name.lowercase() }
        SortMode.ZA -> list.sortedByDescending { it.name.lowercase() }
        SortMode.NEWEST -> list.sortedByDescending { it.added }
    }

    // ---------- Details ----------
    var movieInfo by mutableStateOf<MovieInfo?>(null)
        private set
    var seriesInfo by mutableStateOf<SeriesInfo?>(null)
        private set
    var detailLoading by mutableStateOf(false)
        private set
    var detailError by mutableStateOf<String?>(null)
        private set

    /** Player se wapas aane par resume/recent dobara parhne ke liye. */
    var resumeTick by mutableIntStateOf(0)
        private set

    fun onResumeFromPlayer() {
        resumeTick++
        refreshFavs()
    }

    fun open(s: Stream, onPlayLive: () -> Unit) {
        when (s.kind) {
            Kind.LIVE -> { playLive(listOf(s), 0); onPlayLive() }
            Kind.MOVIE -> openMovie(s)
            Kind.SERIES -> openSeries(s)
        }
    }

    fun openMovie(s: Stream) {
        movieInfo = null; detailError = null
        go(Screen.MovieDetail(s))
        val x = api ?: return
        detailLoading = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { x.movieInfo(s) } }
            r.onSuccess { movieInfo = it }.onFailure { detailError = it.message }
            detailLoading = false
        }
    }

    fun openSeries(s: Stream) {
        seriesInfo = null; detailError = null
        go(Screen.SeriesDetail(s))
        val x = api ?: return
        detailLoading = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { x.seriesInfo(s) } }
            r.onSuccess { seriesInfo = it }.onFailure { detailError = it.message }
            detailLoading = false
        }
    }

    // ---------- Playback ----------
    fun playLive(list: List<Stream>, index: Int) {
        val x = api ?: return
        val a = account ?: return
        Playback.account = a
        Playback.items = list.map {
            PlayItem(it.name, x.liveUrl(it.id, store.liveHls), Kind.LIVE, null, it.id, it.icon, it)
        }
        Playback.index = index.coerceIn(0, (list.size - 1).coerceAtLeast(0))
        list.getOrNull(index)?.let { store.addRecent(a, it); refreshFavs() }
    }

    fun playMovie(s: Stream, ext: String) {
        val x = api ?: return
        val a = account ?: return
        Playback.account = a
        Playback.items = listOf(PlayItem(s.name, x.movieUrl(s.id, ext), Kind.MOVIE, "movie_${s.id}", s.id, s.icon, s))
        Playback.index = 0
        store.addRecent(a, s); refreshFavs()
    }

    fun playEpisodes(series: Stream, episodes: List<Episode>, index: Int) {
        val x = api ?: return
        val a = account ?: return
        Playback.account = a
        Playback.items = episodes.map {
            val t = "${series.name} - S${it.season}E${it.number}" + if (it.title.isNotBlank()) " · ${it.title}" else ""
            PlayItem(t, x.episodeUrl(it.id, it.ext), Kind.SERIES, "ep_${it.id}", it.id, it.image, null)
        }
        Playback.index = index
        store.addRecent(a, series); refreshFavs()
    }

    // ---------- App update (GitHub) ----------
    private fun checkUpdate() {
        viewModelScope.launch {
            val v = withContext(Dispatchers.IO) {
                runCatching {
                    val url = "https://raw.githubusercontent.com/${BuildConfig.REPO_SLUG}/${BuildConfig.BRANCH}/version.json?t=" +
                        System.currentTimeMillis() / 60_000
                    val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                    c.connectTimeout = 10_000; c.readTimeout = 10_000
                    val body = c.inputStream.bufferedReader().use { it.readText() }
                    c.disconnect()
                    val o = JSONObject(body)
                    AppVersion(o.optInt("version_code"), o.optString("version_name"), o.optString("apk_url"), o.optString("message"))
                }.getOrNull()
            }
            if (v != null && v.code > BuildConfig.VERSION_CODE) {
                // Device ke processor ke hisaab se sahi APK
                val arm64 = android.os.Build.SUPPORTED_ABIS.contains("arm64-v8a")
                val file = if (arm64) "NXPlayer-arm64.apk" else "NXPlayer-armv7.apk"
                update = v.copy(apkUrl = "https://github.com/${BuildConfig.REPO_SLUG}/releases/latest/download/$file")
            }
        }
    }

    init {
        reset(Screen.Splash)
        viewModelScope.launch {
            delay(900)
            val cur = store.currentAccount()
            if (cur != null) login(cur, auto = true)
            else reset(if (accounts.isEmpty()) Screen.AddAccount else Screen.Accounts)
        }
        checkUpdate()
    }
}
