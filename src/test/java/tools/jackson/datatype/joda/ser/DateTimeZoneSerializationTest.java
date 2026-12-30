package tools.jackson.datatype.joda.ser;

import java.util.TimeZone;

import org.joda.time.*;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.core.json.JsonWriteFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.cfg.DateTimeFeature;

import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

// Tests for choice of time zone to use (own, context, `@JsonFormat`), and for
// writing of zone id
public class DateTimeZoneSerializationTest extends JodaTestBase
{
    static class ExplicitZoneDateTime {
        @JsonFormat(timezone = "Asia/Taipei")
        public DateTime value;

        public ExplicitZoneDateTime(DateTime v) { value = v; }
    }

    static class ExplicitZoneWithPatternDateTime {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Taipei")
        public DateTime value;

        public ExplicitZoneWithPatternDateTime(DateTime v) { value = v; }
    }

    // NOTE: Europe/Budapest is +01:00 in winter

    static class Wrapper3Z<T> {
        @JsonFormat(shape = JsonFormat.Shape.STRING,
                pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS ZZZ", timezone = "Europe/Budapest")
        public T value;

        Wrapper3Z(T v) { value = v; }
    }

    static class Wrapper2Z<T> {
        @JsonFormat(shape = JsonFormat.Shape.STRING,
                pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS ZZ", timezone = "Europe/Budapest")
        public T value;

        Wrapper2Z(T v) { value = v; }
    }

    static class Wrapper1Z<T> {
        @JsonFormat(shape = JsonFormat.Shape.STRING,
                pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS Z", timezone = "Europe/Budapest")
        public T value;

        Wrapper1Z(T v) { value = v; }
    }

    static class ExplicitZoneWithZoneIdDateTime {
        @JsonFormat(timezone = "Asia/Taipei",
                with = JsonFormat.Feature.WRITE_DATES_WITH_ZONE_ID)
        public DateTime value;

        public ExplicitZoneWithZoneIdDateTime(DateTime v) { value = v; }
    }

    static class DateTimeWithZoneId {
        @JsonFormat(shape = JsonFormat.Shape.STRING,
                pattern = "dd-MM-yyyy hh:mm:ss Z",
                with = JsonFormat.Feature.WRITE_DATES_WITH_ZONE_ID)
        public DateTime date;

        public DateTimeWithZoneId(DateTime date) { this.date = date; }
    }

    private final static ObjectMapper MAPPER = mapperWithModuleBuilder()
            .disable(JsonWriteFeature.ESCAPE_FORWARD_SLASHES)
            .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    private final static ObjectWriter CONTEXT_ZONE_WRITER = MAPPER.writer()
            .with(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE);

    private final static ObjectWriter OWN_ZONE_WRITER = MAPPER.writer()
            .without(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE);

    private final static DateTime DT_BUDAPEST = new DateTime(2018, 1, 1, 12, 1, 2, 3,
            DateTimeZone.forID("Europe/Budapest"));
    private final static DateTime DT_UTC = new DateTime(2018, 1, 1, 12, 1, 2, 3,
            DateTimeZone.UTC);

    /*
    /**********************************************************************
    /* Test methods, own vs context vs explicit time zone
    /**********************************************************************
     */

    // [datatype-joda#146]: allow disabling overwriting of timezone
    @Test
    public void testDateTimeSerializationWithOffsets146() throws Exception
    {
        final String inputStr = "2024-12-01T12:00:00.000+02:00";
        final DateTime inputValue = DateTime.parse(inputStr);

        // By default, do adjust timezone to UTC
        assertEquals(q("2024-12-01T10:00:00.000Z"), MAPPER.writeValueAsString(inputValue));
        // But if we disable it, no adjustment
        assertEquals(q(inputStr), OWN_ZONE_WRITER.writeValueAsString(inputValue));
    }

    // [datatype-joda#92]: DateTime serialization result is not same as Java 8 ZonedDateTime
    @Test
    public void dateTimeShouldRetainItsOwnZone() throws Exception
    {
        final TimeZone utc = TimeZone.getTimeZone("UTC");
        DateTime value = new DateTime(2023, 10, 1, 12, 2, 3, 123, DateTimeZone.forID("Asia/Shanghai"));

        assertEquals(q("2023-10-01T12:02:03.123+08:00"),
                OWN_ZONE_WRITER.with(utc).writeValueAsString(value));
        assertEquals(q("2023-10-01T04:02:03.123Z"),
                CONTEXT_ZONE_WRITER.with(utc).writeValueAsString(value));
    }

    // Own zone must be retained even if same as that of the default format (UTC)
    @Test
    public void utcValuesShouldRetainTheirOwnZone() throws Exception
    {
        final TimeZone paris = TimeZone.getTimeZone("Europe/Paris");
        DateTime utc = new DateTime(2020, 1, 1, 0, 0, 0, 0, DateTimeZone.UTC);
        Interval interval = new Interval(utc, utc.plusSeconds(1));

        ObjectWriter ownZone = OWN_ZONE_WRITER.with(paris)
                .without(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS);
        assertEquals(q("2020-01-01T00:00:00.000Z"), ownZone.writeValueAsString(utc));
        assertEquals(q("2020-01-01T00:00:00.000Z/2020-01-01T00:00:01.000Z"),
                ownZone.writeValueAsString(interval));

        ObjectWriter contextZone = CONTEXT_ZONE_WRITER.with(paris)
                .without(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS);
        assertEquals(q("2020-01-01T01:00:00.000+01:00"), contextZone.writeValueAsString(utc));
        assertEquals(q("2020-01-01T01:00:00.000+01:00/2020-01-01T01:00:01.000+01:00"),
                contextZone.writeValueAsString(interval));
    }

    // Explicit `@JsonFormat(timezone)` has precedence over both own and context zone
    @Test
    public void explicitZoneShouldOverrideOwnZone() throws Exception
    {
        DateTime value = new DateTime(2020, 1, 1, 1, 0, 0, 0, DateTimeZone.forID("Europe/Paris"));
        for (ObjectWriter w : new ObjectWriter[] { OWN_ZONE_WRITER, CONTEXT_ZONE_WRITER }) {
            w = w.with(TimeZone.getTimeZone("UTC"));
            assertEquals(a2q("{'value':'2020-01-01T08:00:00.000+08:00'}"),
                    w.writeValueAsString(new ExplicitZoneDateTime(value)));
            assertEquals(a2q("{'value':'2020-01-01 08:00:00'}"),
                    w.writeValueAsString(new ExplicitZoneWithPatternDateTime(value)));
        }
    }

    /*
    /**********************************************************************
    /* Test methods, pattern with time zone [datatype-joda#98]
    /**********************************************************************
     */

    @Test
    public void patternShouldNotEraseTimeZone() throws Exception
    {
        // DateTime already in Europe/Budapest zone (no shift)
        _verifyValue("2018-01-01T12:01:02.003 Europe/Budapest", new Wrapper3Z<>(DT_BUDAPEST));
        // DateTime in UTC, should shift +1h
        _verifyValue("2018-01-01T13:01:02.003 Europe/Budapest", new Wrapper3Z<>(DT_UTC));

        _verifyValue("2018-01-01T��:��:��.000 ",
                new Wrapper3Z<>(new LocalDate(2018,1,1)));
        _verifyValue("����-��-��T12:01:02.003 ",
                new Wrapper3Z<>(new LocalTime(12,1,2,3)));
        _verifyValue("2018-01-01T12:01:02.003 ",
                new Wrapper3Z<>(new LocalDateTime(2018,1,1,12,1,2,3)));
    }

    @Test
    public void patternShouldNotEraseTimeZoneWithZZ() throws Exception
    {
        _verifyValue("2018-01-01T12:01:02.003 +01:00", new Wrapper2Z<>(DT_BUDAPEST));
        _verifyValue("2018-01-01T13:01:02.003 +01:00", new Wrapper2Z<>(DT_UTC));
    }

    @Test
    public void patternShouldNotEraseTimeZoneWithZ() throws Exception
    {
        _verifyValue("2018-01-01T12:01:02.003 +0100", new Wrapper1Z<>(DT_BUDAPEST));
        _verifyValue("2018-01-01T13:01:02.003 +0100", new Wrapper1Z<>(DT_UTC));
    }

    private void _verifyValue(String expValue, Object wrapper) throws Exception {
        assertEquals("{\"value\":\""+expValue+"\"}", MAPPER.writeValueAsString(wrapper));
    }

    /*
    /**********************************************************************
    /* Test methods, writing zone id
    /**********************************************************************
     */

    @Test
    public void testJacksonAnnotatedPOJOWithDateWithTimezoneToJson() throws Exception
    {
        final String zoneId = "Asia/Krasnoyarsk";
        String json = MAPPER.writeValueAsString(new DateTimeWithZoneId(
                new DateTime(2015, 11, 23, 22, 06, 39, DateTimeZone.forID(zoneId))));
        // 30-Jun-2016, tatu: Exact time seems to vary a bit based on DST, so let's actually
        //    just verify appending of timezone id itself:
        assertTrue(json.contains("\"23-11-2015"), "Should contain time prefix, did not: "+json);
        assertTrue(json.contains("["+zoneId+"]"), "Should contain zone id, does not: "+json);
    }

    // Explicit `@JsonFormat(timezone)` has precedence when writing zone id too
    @Test
    public void explicitZoneShouldOverrideOwnZoneWithZoneId() throws Exception
    {
        DateTime value = new DateTime(2020, 1, 1, 1, 0, 0, 0, DateTimeZone.forID("Europe/Paris"));
        for (ObjectWriter w : new ObjectWriter[] { OWN_ZONE_WRITER, CONTEXT_ZONE_WRITER }) {
            w = w.with(TimeZone.getTimeZone("UTC"));
            assertEquals(a2q("{'value':'2020-01-01T08:00:00.000+08:00[Asia/Taipei]'}"),
                    w.writeValueAsString(new ExplicitZoneWithZoneIdDateTime(value)));
        }
    }
}
