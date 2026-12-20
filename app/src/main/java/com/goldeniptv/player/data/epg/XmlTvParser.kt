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
        // SimpleDateFormat is mutable, so keep two instances per parse, not per programme.
        val formatWithZone = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
        val formatUtc = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        fun date(value: String): Long {
            if (value.isBlank()) return 0L
            val clean = value.trim()
            return try { formatWithZone.parse(clean)?.time ?: 0L }
            catch (_: java.text.ParseException) {
                try { formatUtc.parse(clean)?.time ?: 0L } catch (_: java.text.ParseException) { 0L }
            }
        }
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
                        val startMs = date(start)
                        val stopMs = date(stop)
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

}
