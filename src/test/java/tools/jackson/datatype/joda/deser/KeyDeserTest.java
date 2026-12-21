package tools.jackson.datatype.joda.deser;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.joda.time.Duration;
import org.joda.time.LocalDate;
import org.joda.time.LocalDateTime;
import org.joda.time.LocalTime;
import org.joda.time.Period;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

public class KeyDeserTest extends JodaTestBase
{
    /*
    /**********************************************************
    /* Test methods
    /**********************************************************
     */

    private final static ObjectMapper MAPPER = mapperWithModule();

    /*
    /**********************************************************
    /* Tests for key deserializers
    /**********************************************************
     */
    
    @Test
    public void testDateTimeKeyDeserialize() throws IOException {

        final String json = "{" + q("1970-01-01T00:00:00.000Z") + ":0}";
        final Map<DateTime,?> map = MAPPER.readValue(json, new TypeReference<Map<DateTime, String>>() { });

        assertNotNull(map);
        assertTrue(map.containsKey(DateTime.parse("1970-01-01T00:00:00.000Z")));
    }

    // Key without offset must be resolved using context time zone (and not
    // JVM default one), with or without adjustment
    @Test
    public void testDateTimeKeyDeserializeWithoutOffset() throws IOException {
        final String json = "{" + q("2020-01-01T00:00:00") + ":0}";
        for (String zoneId : new String[] { "Asia/Kolkata", "America/Los_Angeles" }) {
            final DateTimeZone tz = DateTimeZone.forID(zoneId);
            final DateTime exp = new DateTime(2020, 1, 1, 0, 0, 0, tz);
            for (boolean adjust : new boolean[] { true, false }) {
                final ObjectMapper mapper = adjust
                        ? mapperWithModule(tz.toTimeZone()) : mapperWithoutAdjust(tz.toTimeZone());
                final Map<DateTime,?> map = mapper.readValue(json,
                        new TypeReference<Map<DateTime, String>>() { });
                assertEquals(1, map.size());
                final DateTime key = map.keySet().iterator().next();
                assertEquals(exp.getMillis(), key.getMillis(), "adjust: "+adjust);
                assertEquals(tz, key.getZone(), "adjust: "+adjust);
            }
        }
    }

    // Overflowing key must not wrap around to the other end of the timeline
    @Test
    public void testDateTimeKeyDeserializeFailsForOverflowingYear() throws IOException {
        final String json = "{" + q("292278994-12-31T00:00:00Z") + ":0}";
        for (boolean adjust : new boolean[] { true, false }) {
            final ObjectMapper mapper = adjust ? MAPPER : mapperWithoutAdjust("UTC");
            InvalidFormatException e = assertThrows(InvalidFormatException.class,
                    () -> mapper.readValue(json, new TypeReference<Map<DateTime, String>>() { }));
            verifyException(e, "instant out of supported range (overflow)");
        }
    }

    @Test
    public void testLocalDateKeyDeserialize() throws IOException {

        final String json = "{" + q("2014-05-23") + ":0}";
        final Map<LocalDate,?> map = MAPPER.readValue(json, new TypeReference<Map<LocalDate, String>>() { });

        assertNotNull(map);
        assertTrue(map.containsKey(LocalDate.parse("2014-05-23")));
    }

    // Keys with year outside of supported range must be reported: Joda would
    // silently wrap around to the other end of the range
    @Test
    public void testLocalDateKeysFailForOutOfRangeYear() throws Exception {
        _verifyOutOfRangeYearKey("-292275055-01-01", new TypeReference<Map<LocalDate, String>>() { });
        _verifyOutOfRangeYearKey("292278994-12-31", new TypeReference<Map<LocalDate, String>>() { });
        _verifyOutOfRangeYearKey("-292275055-01-01T00:00",
                new TypeReference<Map<LocalDateTime, String>>() { });
        _verifyOutOfRangeYearKey("292278994-12-31T00:00",
                new TypeReference<Map<LocalDateTime, String>>() { });
    }

    // ... but keys at the ends of the supported range are fine
    @Test
    public void testLocalDateKeysAtYearRangeEnds() throws Exception {
        Map<LocalDate, String> dates = MAPPER.readValue(
                "{" + q("292278993-12-31") + ":0," + q("-292275054-01-01") + ":1}",
                new TypeReference<Map<LocalDate, String>>() { });
        assertTrue(dates.containsKey(new LocalDate(292278993, 12, 31)));
        assertTrue(dates.containsKey(new LocalDate(-292275054, 1, 1)));
        Map<LocalDateTime, String> dts = MAPPER.readValue(
                "{" + q("292278993-12-31T00:00") + ":0," + q("-292275054-01-01T00:00") + ":1}",
                new TypeReference<Map<LocalDateTime, String>>() { });
        assertTrue(dts.containsKey(new LocalDateTime(292278993, 12, 31, 0, 0)));
        assertTrue(dts.containsKey(new LocalDateTime(-292275054, 1, 1, 0, 0)));
    }

    // ... including years far outside the range (could wrap around multiple times)
    @Test
    public void testLocalDateKeysFailForFarOutOfRangeYear() throws Exception {
        for (String year : new String[] { "600000000", "999999999", "-600000000", "-999999999" }) {
            _verifyOutOfRangeYearKey(year + "-06-15", new TypeReference<Map<LocalDate, String>>() { });
            _verifyOutOfRangeYearKey(year + "-06-15T12:00",
                    new TypeReference<Map<LocalDateTime, String>>() { });
        }
    }

    private void _verifyOutOfRangeYearKey(String key, TypeReference<?> type) {
        final String json = "{" + q(key) + ":0}";
        try {
            Object result = MAPPER.readValue(json, type);
            fail("Should not pass, got: "+result.getClass().getName());
        } catch (InvalidFormatException e) {
            verifyException(e, "for year must be in the range");
            assertEquals(key, e.getValue());
        }
    }

    @Test
    public void testLocalTimeKeyDeserialize() throws IOException {

        final String json = "{" + q("00:00:00.000") + ":0}";
        final Map<LocalTime,?> map = MAPPER.readValue(json, new TypeReference<Map<LocalTime, String>>() { });
        assertNotNull(map);
        assertTrue(map.containsKey(LocalTime.parse("00:00:00.000")));
    }
    @Test
    public void testLocalDateTimeKeyDeserialize() throws IOException {

        final String json = "{" + q("2014-05-23T00:00:00.000") + ":0}";
        final Map<LocalDateTime,?> map = MAPPER.readValue(json, new TypeReference<Map<LocalDateTime, String>>() { });
        assertNotNull(map);
        assertTrue(map.containsKey(LocalDateTime.parse("2014-05-23T00:00:00.000")));
    }

    // Empty key is not valid for any of the key types and must be reported like
    // other invalid keys, instead of being deserialized as a `null` key
    @Test
    public void testEmptyKeyFails() throws Exception {
        _verifyEmptyKeyFails(DateTime.class, new TypeReference<Map<DateTime, String>>() { });
        _verifyEmptyKeyFails(LocalDate.class, new TypeReference<Map<LocalDate, String>>() { });
        _verifyEmptyKeyFails(LocalDateTime.class, new TypeReference<Map<LocalDateTime, String>>() { });
        _verifyEmptyKeyFails(LocalTime.class, new TypeReference<Map<LocalTime, String>>() { });
        _verifyEmptyKeyFails(Duration.class, new TypeReference<Map<Duration, String>>() { });
        _verifyEmptyKeyFails(Period.class, new TypeReference<Map<Period, String>>() { });
    }

    private void _verifyEmptyKeyFails(Class<?> keyType, TypeReference<?> type) {
        final String json = "{" + q("") + ":0}";
        try {
            Object result = MAPPER.readValue(json, type);
            fail("Should not pass, got: "+result);
        } catch (InvalidFormatException e) {
            verifyException(e, "Cannot deserialize Map key of type `"+keyType.getName()+"`");
            verifyException(e, "from String \"\"");
            assertEquals("", e.getValue());
        }
    }
}
