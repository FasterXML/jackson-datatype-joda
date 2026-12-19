package tools.jackson.datatype.joda.deser;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.joda.time.Interval;
import org.joda.time.chrono.ISOChronology;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

public class IntervalDeserTest extends JodaTestBase
{
    static class FormattedInterval {
        @JsonFormat(timezone = "Asia/Tokyo")
        public Interval interval;
    }

    private final static ObjectMapper MAPPER = mapperWithModule();

    @Test
    public void testIntervalDeser() throws IOException
    {
        Interval interval = MAPPER.readValue(q("1396439982-1396440001"), Interval.class);
        assertEquals(1396439982, interval.getStartMillis());
        assertEquals(1396440001, interval.getEndMillis());

        interval = MAPPER.readValue(q("-100-1396440001"), Interval.class);
        assertEquals(-100, interval.getStartMillis());
        assertEquals(1396440001, interval.getEndMillis());
        
        assertEquals(ISOChronology.getInstance(DateTimeZone.UTC), interval.getChronology());
    }

    @Test
    public void testIntervalDeserWithTimeZone() throws IOException
    {
        ObjectMapper mapper = mapperWithModule("Europe/Paris");

        Interval interval = mapper.readValue(q("1396439982-1396440001"), Interval.class);
        assertEquals(1396439982, interval.getStartMillis());
        assertEquals(1396440001, interval.getEndMillis());
        assertEquals(ISOChronology.getInstance(DateTimeZone.forID("Europe/Paris")), interval.getChronology());

        mapper = mapperWithModule("America/Los_Angeles");

        interval = mapper.readValue(q("-100-1396440001"), Interval.class);
        assertEquals(-100, interval.getStartMillis());
        assertEquals(1396440001, interval.getEndMillis());
        assertEquals(ISOChronology.getInstance(DateTimeZone.forID("America/Los_Angeles")), interval.getChronology());
    }
    
    @Test
    public void testIntervalDeserWithTypeInfo() throws IOException
    {
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addMixIn(Interval.class, MixinForPolymorphism.class)
                .build();
        Interval interval= mapper.readValue("[\"org.joda.time.Interval\",\"1396439982-1396440001\"]", Interval.class);
        assertEquals(1396439982, interval.getStartMillis());
        assertEquals(1396440001, interval.getEndMillis());
    }

    @Test
    public void testIntervalDeserFromIso8601WithTimezoneWithContextTimeZone() throws IOException
    {
        final ObjectMapper mapper = mapperWithModule("GMT-2:00");
        final Interval expectedInterval = new Interval(1000, 2000, DateTimeZone.forOffsetHours(-2));
        final Interval actualInterval =
                mapper.readValue(q("1970-01-01T06:00:01.000+06:00/1970-01-01T06:00:02.000+06:00"), Interval.class);

        assertEquals(expectedInterval, actualInterval);
    }

    @Test
    public void testIntervalDeserFromIso8601WithTimezoneWithoutContextTimeZone() throws IOException
    {
        final ObjectMapper mapper = mapperWithoutAdjust("UTC");
        final Interval expectedInterval = new Interval(1000, 2000, DateTimeZone.forOffsetHours(6));
        final Interval actualInterval =
                mapper.readValue(q("1970-01-01T06:00:01.000+06:00/1970-01-01T06:00:02.000+06:00"), Interval.class);

        assertEquals(expectedInterval, actualInterval);
    }

    @Test
    public void testIntervalDeserFromIso8601WithTimezoneWithDefaultTimeZone() throws IOException
    {
        final Interval expectedInterval = new Interval(1000, 2000, DateTimeZone.UTC);
        final Interval actualInterval =
                MAPPER.readValue(q("1970-01-01T06:00:01.000+06:00/1970-01-01T06:00:02.000+06:00"), Interval.class);

        assertEquals(expectedInterval, actualInterval);
    }

    // Values without offset must be resolved using context time zone (and
    // not JVM default one), same as for `DateTime`
    @Test
    public void testIntervalDeserWithoutOffsetUsesContextTimeZone() throws IOException
    {
        for (String zoneId : new String[] { "Asia/Kolkata", "America/Los_Angeles" }) {
            final DateTimeZone tz = DateTimeZone.forID(zoneId);
            final Interval exp = new Interval(new DateTime(2020, 1, 1, 0, 0, 0, tz),
                    new DateTime(2020, 1, 2, 0, 0, 0, tz));
            for (boolean adjust : new boolean[] { true, false }) {
                final ObjectMapper mapper = adjust
                        ? mapperWithModule(tz.toTimeZone()) : mapperWithoutAdjust(tz.toTimeZone());
                for (String value : new String[] {
                        "2020-01-01T00:00:00/2020-01-02T00:00:00",
                        "2020-01-01/2020-01-02",
                        "2020-01-01T00:00:00/P1D",
                        "P1D/2020-01-02T00:00:00",
                }) {
                    assertEquals(exp, mapper.readValue(q(value), Interval.class),
                            "value '"+value+"', adjust: "+adjust);
                }
            }
        }
    }

    @Test
    public void testIntervalDeserWithoutOffsetUsesFormatTimeZone() throws IOException
    {
        final DateTimeZone tokyo = DateTimeZone.forID("Asia/Tokyo");
        final Interval exp = new Interval(new DateTime(2020, 1, 1, 0, 0, 0, tokyo),
                new DateTime(2020, 1, 2, 0, 0, 0, tokyo));
        final ObjectMapper mapper = mapperWithModule("America/Los_Angeles");
        FormattedInterval result = mapper.readValue(
                "{\"interval\":\"2020-01-01T00:00:00/2020-01-02T00:00:00\"}",
                FormattedInterval.class);
        assertEquals(exp, result.interval);
    }

    // "start-end" (epoch millis) form has no zone information: without
    // adjustment, result uses context time zone (same as ISO form)
    @Test
    public void testIntervalDeserFromMillisWithoutAdjust() throws IOException
    {
        final ObjectMapper mapper = mapperWithoutAdjust("America/Los_Angeles");
        Interval interval = mapper.readValue(q("1396439982-1396440001"), Interval.class);
        assertEquals(1396439982, interval.getStartMillis());
        assertEquals(1396440001, interval.getEndMillis());
        assertEquals(ISOChronology.getInstance(DateTimeZone.forID("America/Los_Angeles")),
                interval.getChronology());
        // and same zone as for ISO form
        assertEquals(interval.getChronology(),
                mapper.readValue(q("2020-01-01/2020-01-02"), Interval.class).getChronology());
    }

    // Our ISO parsing re-implements `Interval.parseWithOffset()` (which can not use
    // other than JVM default zone): verify same results (or failures) with that zone
    @Test
    public void testIntervalDeserSameAsJodaParseWithOffset() throws IOException
    {
        final ObjectMapper mapper = mapperWithoutAdjust(DateTimeZone.getDefault().toTimeZone());
        for (String value : new String[] {
                "2020-01-01T00:00:00/2020-01-02T00:00:00",
                "2020-01-01/2020-01-02",
                "2020-01-01T00:00:00+03:00/2020-01-02T00:00:00-05:00",
                "2020-01-01T00:00:00Z/P1D",
                "2020-01-01T00:00:00/PT36H",
                "P1D/2020-01-02T00:00:00",
                "P1M2DT3H/2020-01-02T00:00:00+03:00",
                "2020-01-01T00:00:00/p1d",
                "p1d/2020-01-02T00:00:00",
                // failures
                "2020-01-01/",
                "/2020-01-02",
                "P1D/P1D",
                "2020-01-02/2020-01-01",
                "2020-01-01/not-a-date",
                "P1D/",
        }) {
            Interval exp = null;
            try {
                exp = Interval.parseWithOffset(value);
            } catch (IllegalArgumentException e) { }
            if (exp == null) {
                try {
                    mapper.readValue(q(value), Interval.class);
                    fail("Should not pass for '"+value+"' (Joda fails)");
                } catch (DatabindException e) { }
            } else {
                assertEquals(exp, mapper.readValue(q(value), Interval.class),
                        "value '"+value+"'");
            }
        }
    }

    @Test
    public void testIntervalDeserFailsForOverflowingPeriod() throws IOException
    {
        for (String value : new String[] {
                "2020-01-01T00:00:00Z/P2147483647Y",
                "-292275054-01-01T00:00:00Z/P-2147483647Y",
                "292278993-12-31T23:59:59.999Z/PT2147483647H",
                "P-2147483647Y/2020-01-01T00:00:00Z",
                "PT2147483647H/-292275054-01-01T00:00:00Z",
                // overflow from applying offset, not period
                "292278994-08-17T07:12:55.807-14:00/PT1S",
        }) {
            verifyInvalidFormat(MAPPER, q(value), Interval.class, value,
                    "Cannot deserialize value of type `org.joda.time.Interval` from String",
                    "value out of range (overflow)");
        }
    }

    // Overflowing start or end must not wrap around to the other end of the timeline
    @Test
    public void testIntervalDeserFailsForOverflowingYear() throws IOException
    {
        for (String value : new String[] {
                "292278994-12-31T00:00:00Z/2020-01-01T00:00:00Z",
                "2020-01-01T00:00:00Z/-292275055-01-01T00:00:00Z",
        }) {
            verifyInvalidFormat(MAPPER, q(value), Interval.class, value,
                    "value out of range (overflow)");
        }
    }

    // Smaller overflows are reported by Joda as out-of-range field values
    // (and not as `ArithmeticException`), but must fail the same way
    @Test
    public void testIntervalDeserFailsForOutOfRangeYear() throws IOException
    {
        final String value = "2020-01-01T00:00:00Z/P300000000Y";
        verifyInvalidFormat(MAPPER, q(value), Interval.class, value,
                "Cannot deserialize value of type `org.joda.time.Interval` from String",
                "for year must be in the range");
    }

    // Problem handler gets to deal with all String value failures
    @Test
    public void testIntervalDeserFailuresWithProblemHandler() throws IOException
    {
        final Interval fallback = new Interval(0L, 1L, DateTimeZone.UTC);
        final ObjectMapper mapper = mapperWithModuleBuilder()
                .addHandler(new DeserializationProblemHandler() {
                    @Override
                    public Object handleWeirdStringValue(DeserializationContext ctxt,
                            Class<?> targetType, String valueToConvert, String failureMsg) {
                        return fallback;
                    }
                })
                .build();
        for (String value : new String[] {
                "20200101", // no separator
                "2020-01-01T00:00:00Z/P2147483647Y", // overflow
                "200-100", // end before start
                "0-9223372036854775808", // out of `long` range
        }) {
            assertEquals(fallback, mapper.readValue(q(value), Interval.class), value);
        }
    }

    @Test
    public void testIntervalDeserFailsForOutOfRangeEpochMillis() throws IOException
    {
        // start, end outside of `long` range for "start-end" (epoch millis) notation
        for (String[] input : new String[][] {
                { "9223372036854775808-9223372036854775809", "9223372036854775808" },
                { "0-9223372036854775808", "9223372036854775808" },
        }) {
            verifyInvalidFormat(MAPPER, q(input[0]), Interval.class, input[0],
                    "Failed to parse number from '"+input[1]+"'");
        }
    }
}
