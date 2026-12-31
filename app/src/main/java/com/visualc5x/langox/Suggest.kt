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
}
