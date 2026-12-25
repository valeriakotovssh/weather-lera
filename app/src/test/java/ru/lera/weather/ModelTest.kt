package ru.lera.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    private val body = """
        {"current":{"time":"2026-01-10T13:15","temperature_2m":-6.6,"apparent_temperature":-11.2,"relative_humidity_2m":81,
          "wind_speed_10m":3.4,"surface_pressure":1000.0,"weather_code":71,"is_day":1},
         "hourly":{"time":["2026-01-10T12:00","2026-01-10T13:00","2026-01-10T14:00"],"temperature_2m":[-7,-6.4,-5],
          "precipitation_probability":[0,null,70],"weather_code":[3,71,73],"is_day":[1,1,1]},
         "daily":{"time":["2026-01-10"],"weather_code":[73],"temperature_2m_max":[-4.4],"temperature_2m_min":[-12.6],
          "sunrise":["2026-01-10T08:54"],"sunset":["2026-01-10T16:18"],"uv_index_max":[0.6],"precipitation_probability_max":[70]}}
    """

    @Test fun parsesAnswer() {
        val f = parseForecast(body)
        assertEquals(-7, f.temp)
        assertEquals(750, f.pressure)
        assertEquals("13:00", f.hours.first().time) // прошедшие часы отброшены
        assertEquals(2, f.hours.size)
        assertEquals(0, f.hours.first().rain)
        assertEquals("08:54", f.sunrise)
        assertEquals(-13, f.days.first().min)
    }

    @Test fun codesAndAdvice() {
        assertEquals(Sky.SNOW, sky(71))
        assertEquals(Sky.STORM, sky(95))
        assertEquals("+3°", signed(3))
        assertEquals("0°", signed(0))
        assertTrue(advice(parseForecast(body)).startsWith("Зимняя"))
    }
}
