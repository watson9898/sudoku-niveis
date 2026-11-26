package br.com.sudokuniveis.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class User(val id: String, val name: String, val pinHash: String, val created: Long)

data class Result(
    val level: Int, val game: Int, val score: Int, val stars: Int,
    val timeSec: Int, val errors: Int, val hints: Int, val date: Long, val won: Boolean,
    val track: Track = Track.CLASSIC,
)

data class Best(val score: Int, val stars: Int, val timeSec: Int)

data class Suggestion(val text: String, val date: Long)

/** Tudo que pertence a um jogador. Guardado como um objeto JSON por usuário. */
class Profile(
    val user: User,
    val best: MutableMap<String, Best> = mutableMapOf(),
    val history: MutableList<Result> = mutableListOf(),
    val suggestions: MutableList<Suggestion> = mutableListOf(),
    val playDays: MutableSet<String> = sortedSetOf(),
    var saved: JSONObject? = null,
) {
    fun completedIn(level: Int, t: Track = Track.CLASSIC) =
        (1..Sudoku.GAMES_PER_LEVEL).count { best.containsKey(t.key(level, it)) }

    /** O nível 1 sempre está aberto; o nível N só abre com os 10 jogos do nível N-1 concluídos. */
    fun isUnlocked(level: Int, t: Track = Track.CLASSIC) =
        level == 1 || completedIn(level - 1, t) == Sudoku.GAMES_PER_LEVEL

    fun highestUnlocked(t: Track = Track.CLASSIC): Int {
        var l = 1
        while (l < t.levels && isUnlocked(l + 1, t)) l++
        return l
    }

    /** Próximo jogo ainda não concluído (no nível mais alto aberto), ou null se terminou o modo. */
    fun nextGame(t: Track = Track.CLASSIC): Pair<Int, Int>? {
        for (l in 1..highestUnlocked(t)) for (g in 1..Sudoku.GAMES_PER_LEVEL)
            if (!best.containsKey(t.key(l, g))) return l to g
        return null
    }

    fun completedTotal(t: Track) = (1..t.levels).sumOf { completedIn(it, t) }

    val totalCompleted get() = best.size
    val totalScore get() = best.values.sumOf { it.score }
    val totalStars get() = best.values.sumOf { it.stars }

    fun streak(today: String = Store.day()): Int {
        val cal = Calendar.getInstance()
        var d = today
        if (!playDays.contains(d)) {
            cal.add(Calendar.DAY_OF_YEAR, -1); d = Store.day(cal.time)
            if (!playDays.contains(d)) return 0
        }
        var n = 0
        while (playDays.contains(d)) { n++; cal.add(Calendar.DAY_OF_YEAR, -1); d = Store.day(cal.time) }
        return n
    }

    /** Registra o fim de uma partida (vitória ou derrota) no histórico. */
    fun record(r: Result) {
        history.add(r)
        while (history.size > 1500) history.removeAt(0)
        if (r.won) {
            playDays.add(Store.day(Date(r.date)))
            val k = r.track.key(r.level, r.game)
            val old = best[k]
            if (old == null || r.score > old.score) {
                best[k] = Best(r.score, maxOf(r.stars, old?.stars ?: 0), if (old == null) r.timeSec else minOf(old.timeSec, r.timeSec))
            } else {
                best[k] = old.copy(stars = maxOf(old.stars, r.stars), timeSec = minOf(old.timeSec, r.timeSec))
            }
        }
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sudoku", Context.MODE_PRIVATE)

    // ---------- Jogadores ----------
    fun users(): List<User> {
        val a = JSONArray(prefs.getString("users", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            User(it.getString("id"), it.getString("name"), it.optString("pin"), it.optLong("created"))
        }
    }

    private fun saveUsers(list: List<User>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("pin", it.pinHash).put("created", it.created)) }
        prefs.edit().putString("users", a.toString()).apply()
    }

    /** Cria um jogador. Retorna null se o nome já existe. */
    fun createUser(name: String, pin: String): User? {
        val n = name.trim()
        if (n.isEmpty() || users().any { it.name.equals(n, ignoreCase = true) }) return null
        val u = User(UUID.randomUUID().toString(), n, if (pin.isBlank()) "" else hash(pin), System.currentTimeMillis())
        saveUsers(users() + u)
        return u
    }

    fun checkPin(u: User, pin: String) = u.pinHash.isEmpty() || u.pinHash == hash(pin)

    fun deleteUser(u: User) {
        saveUsers(users().filter { it.id != u.id })
        prefs.edit().remove("profile.${u.id}").apply()
        if (currentUserId == u.id) currentUserId = null
    }

    var currentUserId: String?
        get() = prefs.getString("current", null)
        set(v) { prefs.edit().putString("current", v).apply() }

    // ---------- Perfil ----------
    fun load(u: User): Profile {
        val p = Profile(u)
        val raw = prefs.getString("profile.${u.id}", null) ?: return p
        try {
            val o = JSONObject(raw)
            o.optJSONObject("best")?.let { b ->
                b.keys().forEach { k ->
                    val x = b.getJSONObject(k)
                    p.best[k] = Best(x.getInt("s"), x.getInt("st"), x.getInt("t"))
                }
            }
            o.optJSONArray("history")?.let { h ->
                for (i in 0 until h.length()) {
                    val x = h.getJSONObject(i)
                    p.history.add(Result(x.getInt("l"), x.getInt("g"), x.getInt("s"), x.getInt("st"),
                        x.getInt("t"), x.getInt("e"), x.getInt("h"), x.getLong("d"), x.optBoolean("w", true),
                        Track.fromId(x.optString("tr"))))
                }
            }
            o.optJSONArray("sug")?.let { s ->
                for (i in 0 until s.length()) {
                    val x = s.getJSONObject(i)
                    p.suggestions.add(Suggestion(x.getString("txt"), x.getLong("d")))
                }
            }
            o.optJSONArray("days")?.let { d -> for (i in 0 until d.length()) p.playDays.add(d.getString(i)) }
            p.saved = o.optJSONObject("saved")
        } catch (_: Exception) { /* perfil corrompido: começa vazio, sem travar o app */ }
        return p
    }

    fun save(p: Profile) {
        val o = JSONObject()
        val b = JSONObject()
        p.best.forEach { (k, v) -> b.put(k, JSONObject().put("s", v.score).put("st", v.stars).put("t", v.timeSec)) }
        o.put("best", b)
        val h = JSONArray()
        p.history.forEach {
            h.put(JSONObject().put("l", it.level).put("g", it.game).put("s", it.score).put("st", it.stars)
                .put("t", it.timeSec).put("e", it.errors).put("h", it.hints).put("d", it.date).put("w", it.won).put("tr", it.track.id))
        }
        o.put("history", h)
        val s = JSONArray()
        p.suggestions.forEach { s.put(JSONObject().put("txt", it.text).put("d", it.date)) }
        o.put("sug", s)
        o.put("days", JSONArray(p.playDays.toList().takeLast(800)))
        p.saved?.let { o.put("saved", it) }
        prefs.edit().putString("profile.${p.user.id}", o.toString()).apply()
    }

    /** Alguém já concluiu um jogo hoje? (o lembrete não incomoda quem já jogou) */
    fun currentUserPlayedToday(): Boolean {
        val id = currentUserId ?: return false
        val u = users().firstOrNull { it.id == id } ?: return false
        return load(u).playDays.contains(day())
    }

    // ---------- Configurações ----------
    var theme: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM)
        set(v) { prefs.edit().putString("theme", v.name).apply() }

    var reminderEnabled: Boolean
        get() = prefs.getBoolean("rem.on", true)
        set(v) { prefs.edit().putBoolean("rem.on", v).apply() }

    var reminderHour: Int
        get() = prefs.getInt("rem.h", 19)
        set(v) { prefs.edit().putInt("rem.h", v).apply() }

    var reminderMinute: Int
        get() = prefs.getInt("rem.m", 0)
        set(v) { prefs.edit().putInt("rem.m", v).apply() }

    var vibrate: Boolean
        get() = prefs.getBoolean("vib", true)
        set(v) { prefs.edit().putBoolean("vib", v).apply() }

    companion object {
        fun day(d: Date = Date()): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d)

        fun hash(pin: String): String =
            MessageDigest.getInstance("SHA-256").digest("sudoku:$pin".toByteArray())
                .joinToString("") { "%02x".format(it) }
    }
}
