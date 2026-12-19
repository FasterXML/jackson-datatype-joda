package tools.jackson.datatype.joda.ser;

import java.util.TimeZone;

import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.joda.time.Interval;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.assertEquals;

// [dataformat-joda#92] DateTime serialization result is not same as Java 8 ZonedDateTime
public class DateTimeOwnZoneSerialization92Test
        extends JodaTestBase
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

    private final ObjectMapper MAPPER = mapperWithModuleBuilder().disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS).build();

    @Test
    public void dateTimeShouldRetainItsOwnZone() throws Exception {
        DateTime jodaZonedDateTime = new DateTime(2023, 10, 1, 12, 2, 3, 123, DateTimeZone.forID("Asia/Shanghai"));

        // without WRITE_DATES_WITH_CONTEXT_TIME_ZONE
        assertEquals("\"2023-10-01T12:02:03.123+08:00\"",
                MAPPER.writer()
                        .with(TimeZone.getTimeZone("UTC"))
                        .without(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE)
                        .writeValueAsString(jodaZonedDateTime));

        // with WRITE_DATES_WITH_CONTEXT_TIME_ZONE
        assertEquals("\"2023-10-01T04:02:03.123Z\"",
                MAPPER.writer()
                        .with(TimeZone.getTimeZone("UTC"))
                        .with(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE)
                        .writeValueAsString(jodaZonedDateTime));
    }

    // Own zone must be retained even if same as that of the default format (UTC)
    @Test
    public void utcValuesShouldRetainTheirOwnZone() throws Exception {
        DateTime utc = new DateTime(2020, 1, 1, 0, 0, 0, 0, DateTimeZone.UTC);
        ObjectWriter w = MAPPER.writer()
                .with(TimeZone.getTimeZone("Europe/Paris"))
                .without(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS);

        ObjectWriter ownZone = w.without(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE);
        assertEquals(q("2020-01-01T00:00:00.000Z"), ownZone.writeValueAsString(utc));
        assertEquals(q("2020-01-01T00:00:00.000Z/2020-01-01T00:00:01.000Z"),
                ownZone.writeValueAsString(new Interval(utc, utc.plusSeconds(1))));

        ObjectWriter contextZone = w.with(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE);
        assertEquals(q("2020-01-01T01:00:00.000+01:00"), contextZone.writeValueAsString(utc));
        assertEquals(q("2020-01-01T01:00:00.000+01:00/2020-01-01T01:00:01.000+01:00"),
                contextZone.writeValueAsString(new Interval(utc, utc.plusSeconds(1))));
    }

    // Explicit `@JsonFormat(timezone)` has precedence over both own and context zone
    @Test
    public void explicitZoneShouldOverrideOwnZone() throws Exception {
        DateTime value = new DateTime(2020, 1, 1, 1, 0, 0, 0, DateTimeZone.forID("Europe/Paris"));
        ObjectWriter w = MAPPER.writer().with(TimeZone.getTimeZone("UTC"));

        for (ObjectWriter w2 : new ObjectWriter[] {
                w.without(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE),
                w.with(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE) }) {
            assertEquals(a2q("{'value':'2020-01-01T08:00:00.000+08:00'}"),
                    w2.writeValueAsString(new ExplicitZoneDateTime(value)));
            assertEquals(a2q("{'value':'2020-01-01 08:00:00'}"),
                    w2.writeValueAsString(new ExplicitZoneWithPatternDateTime(value)));
        }
    }
}
