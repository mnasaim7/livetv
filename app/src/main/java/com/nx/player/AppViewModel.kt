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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface Screen {
    data object Accounts : Screen
    data object AddAccount : Screen
    data object Home : Screen
    data class Browse(val kind: Kind) : Screen
    data class MovieDetail(val stream: Stream) : Screen
    data class SeriesDetail(val stream: Stream) : Screen
    data object Settings : Screen
}

const val CAT_ALL = "__all"
const val CAT_FAV = "__fav"
const val CAT_RECENT = "__recent"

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

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val store = Store(app)

    // ---------- Navigation ----------
    val backStack = mutableStateListOf<Screen>()
    val screen: Screen get() = backStack.lastOrNull() ?: Screen.Accounts

    fun go(s: Screen) { backStack.add(s) }
    fun back(): Boolean {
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
                clearData()
                api = x
                account = acc
                userInfo = info
                store.saveAccount(acc)
                accounts = store.accounts()
                refreshFavs()
                reset(Screen.Home)
            }.onFailure { e ->
                if (auto) {
                    // Internet na ho to bhi purana data/favorites chal jayein
                    api = x
                    account = acc
                    refreshFavs()
                    loginError = e.message
                } else {
                    loginError = e.message ?: "Login nahi hua"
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
        reset(Screen.Accounts)
    }

    fun deleteAccount(acc: Account) {
        store.deleteAccount(acc)
        accounts = store.accounts()
        if (accounts.isEmpty()) reset(Screen.AddAccount)
    }

    // ---------- Data ----------
    val categories = mutableStateMapOf<Kind, List<Category>>()
    val streams = mutableStateMapOf<String, List<Stream>>()
    val loading = mutableStateMapOf<String, Boolean>()
    val errors = mutableStateMapOf<String, String>()
    var favorites by mutableStateOf<List<Stream>>(emptyList())
        private set
    var recent by mutableStateOf<List<Stream>>(emptyList())
        private set

    private fun clearData() {
        categories.clear(); streams.clear(); loading.clear(); errors.clear()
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

    private fun cacheKey(kind: Kind, cat: String) = "${account?.key.hashCode()}_${kind}_$cat"

    fun loadCategories(kind: Kind, force: Boolean = false) {
        val x = api ?: return
        val key = "cats_$kind"
        if (!force && categories[kind] != null) return
        if (loading[key] == true) return
        // Pehle cache dikhao (jaldi khulne ke liye)
        if (categories[kind] == null) {
            store.cache(cacheKey(kind, "cats"))?.let { c ->
                runCatching { Store.catsFromJson(c) }.getOrNull()?.let { categories[kind] = it }
            }
        }
        loading[key] = true
        errors.remove(key)
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    when (kind) {
                        Kind.LIVE -> x.liveCategories()
                        Kind.MOVIE -> x.vodCategories()
                        Kind.SERIES -> x.seriesCategories()
                    }
                }
            }
            r.onSuccess {
                categories[kind] = it
                store.putCache(cacheKey(kind, "cats"), Store.catsToJson(it))
            }.onFailure { errors[key] = it.message ?: "Load nahi hua" }
            loading[key] = false
        }
    }

    fun streamsKey(kind: Kind, cat: String) = "$kind|$cat"

    fun loadStreams(kind: Kind, cat: String, force: Boolean = false) {
        if (cat == CAT_FAV || cat == CAT_RECENT) return
        val x = api ?: return
        val key = streamsKey(kind, cat)
        if (!force && streams[key] != null) return
        if (loading[key] == true) return
        loading[key] = true
        errors.remove(key)
        viewModelScope.launch {
            val catId = if (cat == CAT_ALL) null else cat
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    when (kind) {
                        Kind.LIVE -> x.liveStreams(catId)
                        Kind.MOVIE -> x.vodStreams(catId)
                        Kind.SERIES -> x.series(catId)
                    }
                }
            }
            r.onSuccess { streams[key] = it }
                .onFailure { errors[key] = it.message ?: "Load nahi hua" }
            loading[key] = false
        }
    }

    fun itemsFor(kind: Kind, cat: String): List<Stream>? = when (cat) {
        CAT_FAV -> favorites.filter { it.kind == kind }
        CAT_RECENT -> recent.filter { it.kind == kind }
        else -> streams[streamsKey(kind, cat)]
    }

    /** Player se wapas aane par resume/recent dobara parhne ke liye. */
    var resumeTick by mutableIntStateOf(0)
        private set

    fun onResumeFromPlayer() {
        resumeTick++
        refreshFavs()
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
    /** Live channel: poori category ki list player ko do (channel up/down ke liye). */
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
            if (v != null && v.code > BuildConfig.VERSION_CODE && v.apkUrl.isNotBlank()) update = v
        }
    }

    init {
        val cur = store.currentAccount()
        if (cur != null) {
            reset(Screen.Home)
            login(cur, auto = true)
        } else {
            reset(if (accounts.isEmpty()) Screen.AddAccount else Screen.Accounts)
        }
        checkUpdate()
    }
}
