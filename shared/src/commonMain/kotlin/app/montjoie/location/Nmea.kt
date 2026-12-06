package app.montjoie.location

/** Minimal NMEA parsing. GGA sentences carry altitude above mean sea level (geoid). */
object Nmea {
    /**
     * Returns the MSL altitude in metres from a GGA sentence ($GPGGA, $GNGGA, ...),
     * or null if the sentence is not GGA, has no fix, or no altitude.
     */
    fun parseGgaAltitude(sentence: String): Double? {
        val body = sentence.trim().substringBefore('*')
        if (body.length < 6 || body[0] != '$' || body.substring(3, 6) != "GGA") return null
        val fields = body.split(',')
        if (fields.size < 11) return null
        val quality = fields[6].toIntOrNull() ?: return null
        if (quality == 0) return null
        if (fields[10] != "M") return null
        return fields[9].toDoubleOrNull()
    }
}
