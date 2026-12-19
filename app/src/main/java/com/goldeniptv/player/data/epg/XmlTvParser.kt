package com.goldeniptv.player.data.epg

import android.util.Xml
import com.goldeniptv.player.data.model.EpgProgram
import org.xmlpull.v1.XmlPullParser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Lightweight XMLTV reader. It parses programme metadata; the UI can match by channelId/tvg-id. */
object XmlTvParser {
    fun parse(xml: String, maxPrograms: Int = 20_000): List<EpgProgram> =
        parse(xml.reader(), maxPrograms)

    fun parse(reader: java.io.Reader, maxPrograms: Int = 20_000): List<EpgProgram> {
        val parser = Xml.newPullParser()
        parser.setInput(reader)
        val programs = ArrayList<EpgProgram>()
        var event = parser.eventType
        var channel = ""
        var start = ""
        var stop = ""
        var title = ""
        var description = ""
        var inTitle = false
        var inDesc = false

        while (event != XmlPullParser.END_DOCUMENT && programs.size < maxPrograms) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "programme" -> {
                        channel = parser.getAttributeValue(null, "channel").orEmpty()
                        start = parser.getAttributeValue(null, "start").orEmpty()
                        stop = parser.getAttributeValue(null, "stop").orEmpty()
                        title = ""
                        description = ""
                    }
                    "title" -> inTitle = true
                    "desc" -> inDesc = true
                }
                XmlPullParser.TEXT -> {
                    if (inTitle) title += parser.text.orEmpty()
                    if (inDesc) description += parser.text.orEmpty()
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "title" -> inTitle = false
                    "desc" -> inDesc = false
                    "programme" -> {
                        val startMs = parseXmlTvDate(start)
                        val stopMs = parseXmlTvDate(stop)
                        if (channel.isNotBlank() && title.isNotBlank() && startMs > 0L && stopMs > startMs) {
                            programs += EpgProgram(channel, title.trim(), description.trim(), startMs, stopMs)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return programs
    }

    private fun parseXmlTvDate(value: String): Long {
        if (value.isBlank()) return 0L
        val patterns = listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmmss")
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("ss")) format.timeZone = TimeZone.getTimeZone("UTC")
                return format.parse(value.trim())?.time ?: 0L
            } catch (_: Exception) {
                // Try the next XMLTV timestamp form.
            }
        }
        return 0L
    }
}
