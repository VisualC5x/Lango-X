package com.visualc5x.langox

import android.content.Context

object Suggest {
    @Volatile private var words: Map<String, Long> = emptyMap()

    private val sites = listOf("google.com", "youtube.com", "facebook.com", "instagram.com", "wikipedia.org", "github.com",
        "reddit.com", "twitter.com", "x.com", "duckduckgo.com", "bing.com", "yahoo.com", "amazon.com", "netflix.com",
        "telegram.org", "whatsapp.com", "stackoverflow.com", "linkedin.com", "twitch.tv", "discord.com", "openai.com",
        "claude.ai", "microsoft.com", "apple.com", "mozilla.org", "torproject.org", "brave.com", "startpage.com")

    fun load(c: Context) = Thread {
        words = try {
            c.assets.open("words.txt").bufferedReader().useLines { lines ->
                lines.mapNotNull {
                    val p = it.split(' ')
                    val n = p.getOrNull(1)?.toLongOrNull()
                    if (n == null) null else p[0] to n
                }.toMap()
            }
        } catch (e: Exception) { emptyMap() }
    }.start()

    fun complete(input: String): List<String> {
        val t = input.lowercase()
        if (t.isBlank()) return emptyList()
        val last = t.substringAfterLast(' ')
        val head = t.dropLast(last.length)
        val found = if (last.length < 2) emptyList() else
            words.entries.filter { it.key.startsWith(last) && it.key != last }
                .sortedByDescending { it.value }.take(5).map { head + it.key }
        return sites.filter { it.startsWith(t) }.take(3) + found
    }

    private fun edits(w: String): Sequence<String> = sequence {
        val letters = 'a'..'z'
        for (i in 0..w.length) {
            val a = w.substring(0, i)
            val b = w.substring(i)
            if (b.isNotEmpty()) yield(a + b.substring(1))
            if (b.length > 1) yield(a + b[1] + b[0] + b.substring(2))
            for (ch in letters) {
                if (b.isNotEmpty()) yield(a + ch + b.substring(1))
                yield(a + ch + b)
            }
        }
    }

    private fun word(w: String): String {
        if (w.length < 3 || w.any { it !in 'a'..'z' }) return w
        val own = words[w] ?: 0L
        val floor = maxOf(own * 50, 1000L)
        var best = edits(w).filter { (words[it] ?: 0L) > floor }.maxByOrNull { words[it]!! }
        if (best == null && own == 0L && w.length in 5..10)
            best = edits(w).flatMap { edits(it) }.filter { (words[it] ?: 0L) > 5000 }.maxByOrNull { words[it]!! }
        return best ?: w
    }

    fun fix(input: String): String? {
        val text = input.trim().lowercase()
        if (text.isEmpty() || text.length > 80) return null
        if (!text.contains(' ') && text.contains('.')) {
            val host = text.removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')
            if (host in sites) return null
            val near = edits(host.substringBeforeLast('.')).map { it + "." + host.substringAfterLast('.') }.toHashSet()
            val domains = edits(host.substringAfterLast('.')).map { host.substringBeforeLast('.') + "." + it }.toHashSet()
            return sites.firstOrNull { it.length > 6 && (it in near || it in domains) }
        }
        if (words.isEmpty()) return null
        val fixed = text.split(Regex("\\s+")).joinToString(" ") { word(it) }
        return if (fixed != text) fixed else null
    }
}
