package app.montjoie

/** Degrees to radians, as Java's Math.toRadians does it (one multiplication, so the same result). */
fun toRadians(degrees: Double): Double = degrees * 0.017453292519943295

/** Radians to degrees, as Java's Math.toDegrees does it. */
fun toDegrees(radians: Double): Double = radians * 57.29577951308232
