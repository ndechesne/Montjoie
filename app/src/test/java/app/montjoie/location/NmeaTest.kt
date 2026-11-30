package app.montjoie.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NmeaTest {
    @Test
    fun parsesGgaAltitude() {
        assertEquals(61.7, Nmea.parseGgaAltitude("\$GNGGA,092750.000,5321.6802,N,00630.3372,W,1,8,1.03,61.7,M,55.2,M,,*76")!!, 1e-9)
        assertEquals(1234.5, Nmea.parseGgaAltitude("\$GPGGA,123519,4807.038,N,01131.000,E,2,08,0.9,1234.5,M,46.9,M,,*47\r\n")!!, 1e-9)
    }

    @Test
    fun rejectsNoFixAndOtherSentences() {
        assertNull(Nmea.parseGgaAltitude("\$GPGGA,123519,,,,,0,00,,,M,,M,,*66"))
        assertNull(Nmea.parseGgaAltitude("\$GPRMC,123519,A,4807.038,N,01131.000,E,022.4,084.4,230394,003.1,W*6A"))
        assertNull(Nmea.parseGgaAltitude(""))
        assertNull(Nmea.parseGgaAltitude("garbage"))
    }
}
