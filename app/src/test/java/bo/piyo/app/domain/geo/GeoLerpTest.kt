package bo.piyo.app.domain.geo

import bo.piyo.app.domain.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Test

class GeoLerpTest {
    private val a = LatLng(-17.7834, -63.1821)
    private val b = LatLng(-17.7860, -63.1790)

    @Test fun endpoints() {
        assertEquals(a, Geo.lerp(a, b, 0f))
        assertEquals(b.lat, Geo.lerp(a, b, 1f).lat, 1e-12)
        assertEquals(b.lng, Geo.lerp(a, b, 1f).lng, 1e-12)
    }

    @Test fun halfwayIsHalfTheDistance() {
        val mid = Geo.lerp(a, b, 0.5f)
        assertEquals(Geo.distanceM(a, b) / 2, Geo.distanceM(a, mid), 0.5)
        assertEquals(Geo.distanceM(a, mid), Geo.distanceM(mid, b), 0.5)
    }

    // Lat/lng stay in Double: a Float vector would round Santa Cruz coordinates to ~0.5 m and make the dot jitter.
    @Test fun keepsSubMetrePrecision() {
        val near = LatLng(a.lat + 1e-6, a.lng)
        assertEquals(Geo.distanceM(a, near) / 2, Geo.distanceM(a, Geo.lerp(a, near, 0.5f)), 0.01)
    }
}
