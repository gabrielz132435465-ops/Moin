package de.bergform.app.importer

import android.content.ContentResolver
import android.net.Uri
import de.bergform.app.data.RideEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID
import kotlin.math.*

object TrackImporter {
    suspend fun read(resolver: ContentResolver, uri: Uri): RideEntity = withContext(Dispatchers.IO) {
        val name = resolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) c.getString(i) else "Import"
        } ?: "Import"
        val text = resolver.openInputStream(uri)?.bufferedReader()?.use(BufferedReader::readText)
            ?: error("Datei konnte nicht geöffnet werden")
        require(text.length < 30_000_000) { "Datei ist zu groß" }
        val points = if (name.endsWith(".gpx", true) || text.contains("<gpx")) parseGpx(text) else parseFitUnsupported()
        require(points.size >= 2) { "Keine ausreichenden GPS-Punkte gefunden" }
        var distance = 0.0; var gain = 0.0
        for (i in 1 until points.size) {
            distance += haversine(points[i-1].first, points[i-1].second, points[i].first, points[i].second)
            val delta = points[i].third - points[i-1].third
            if (delta in 1.0..100.0) gain += delta
        }
        val duration = (points.last().fourth - points.first().fourth).coerceAtLeast(0L)
        RideEntity(sourceId = "file:${UUID.randomUUID()}", title = name.substringBeforeLast('.'), startedAt = points.first().fourth,
            durationSeconds = duration, distanceMeters = distance, elevationGainMeters = gain,
            avgSpeedKmh = if (duration > 0) distance / duration * 3.6 else 0.0, source = "file")
    }
    private data class P(val lat: Double, val lon: Double, val ele: Double, val time: Long) {
        val first get() = lat; val second get() = lon; val third get() = ele; val fourth get() = time
    }
    private fun parseGpx(xml: String): List<P> {
        val parser = XmlPullParserFactory.newInstance().newPullParser(); parser.setInput(xml.reader())
        val out = mutableListOf<P>(); var lat = 0.0; var lon = 0.0; var ele = 0.0; var time = 0L; var tag = ""
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> { tag = parser.name; if (tag == "trkpt" || tag == "rtept") { lat = parser.getAttributeValue(null,"lat")?.toDoubleOrNull() ?: 0.0; lon = parser.getAttributeValue(null,"lon")?.toDoubleOrNull() ?: 0.0; ele = 0.0; time = 0L } }
                XmlPullParser.TEXT -> when (tag) { "ele" -> ele = parser.text.trim().toDoubleOrNull() ?: ele; "time" -> time = runCatching { java.time.Instant.parse(parser.text.trim()).toEpochMilli() }.getOrDefault(time) }
                XmlPullParser.END_TAG -> if (parser.name == "trkpt" || parser.name == "rtept") out += P(lat,lon,ele,time)
            }; parser.next()
        }; return out
    }
    private fun parseFitUnsupported(): List<P> = error("FIT-Import benötigt einen FIT-Decoder. Bitte GPX verwenden; FIT-Unterstützung ist vorbereitet, aber noch nicht integriert.")
    private fun haversine(a: Double,b: Double,c: Double,d: Double): Double { val r=6371000.0; val x=Math.toRadians(c-a); val y=Math.toRadians(d-b); val h=sin(x/2).pow(2)+cos(Math.toRadians(a))*cos(Math.toRadians(c))*sin(y/2).pow(2); return 2*r*asin(sqrt(h)) }
}
