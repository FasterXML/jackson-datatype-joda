package tools.jackson.datatype.joda.deser;

import java.io.IOException;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;

import org.joda.time.*;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for verifying limited interoperability for Joda time.
 * Basic support is added for handling {@link DateTime}; more can be
 * added over time if and when requested.
 */
public class DateTimeDeserTest extends JodaTestBase
{
    static class ReadableDateTimeWithoutContextTZOverride {
        @JsonFormat(without = JsonFormat.Feature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
        public ReadableDateTime time;
    }

    static class ReadableDateTimeWithContextTZOverride {
        @JsonFormat(with = JsonFormat.Feature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
        public ReadableDateTime time;
    }

    static class BracketPatternBean {
        @JsonFormat(pattern = "yyyy-MM-dd'['HH']'", timezone = "UTC")
        public DateTime value;
    }

    static class BracketOffsetPatternBean {
        @JsonFormat(pattern = "yyyy-MM-dd'['ZZ']'", timezone = "UTC")
        public DateTime value;
    }

    static class BracketInMiddlePatternBean {
        @JsonFormat(pattern = "yyyy'['MM']'dd", timezone = "UTC")
        public DateTime value;
    }

    static class Issue93Bean {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        public DateTime jodaDateTime;
    }

    static class ExplicitZoneBean {
        @JsonFormat(timezone = "Asia/Tokyo")
        public DateTime value;
    }

    /*
    /**********************************************************
    /* Tests for DateTime (and closely related)
    /**********************************************************
     */

    private final static ObjectMapper MAPPER = mapperWithModule();
    private final static ObjectReader READER = MAPPER.readerFor(DateTime.class);

    /**
     * Ok, then: should be able to convert from JSON String or Number,
     * with standard deserializer we provide.
     */
    @Test
    public void testDeserFromNumber() throws IOException
    {
        Calendar cal = new GregorianCalendar(TimeZone.getTimeZone("GMT"));
        // use some arbitrary but non-default time point (after 1.1.1970)
        cal.set(Calendar.YEAR, 1972);
        long timepoint = cal.getTime().getTime();

        // Ok, first: using JSON number (milliseconds since epoch)
        DateTime dt = READER.readValue(String.valueOf(timepoint));
        assertEquals(timepoint, dt.getMillis());

        // And then ISO-8601 String
        dt = READER.readValue(q("1972-12-28T12:00:01.000+0000"));
        assertEquals("1972-12-28T12:00:01.000Z", dt.toString());
    }

    @Test
    public void testDeserReadableDateTime() throws IOException
    {
        ReadableDateTime date = MAPPER.readValue(q("1972-12-28T12:00:01.000+0000"),
                ReadableDateTime.class);
        assertEquals("1972-12-28T12:00:01.000Z", date.toString());
    }

    // [datatype-joda#8]
    @Test
    public void testDeserReadableDateTimeWithTimeZoneInfo() throws IOException
    {
        TimeZone timeZone = TimeZone.getTimeZone("GMT-6");
        final ObjectMapper mapper = mapperWithModule(timeZone);
        DateTimeZone dateTimeZone = DateTimeZone.forTimeZone(timeZone);
        ReadableDateTime date = mapper.readValue(q("1972-12-28T12:00:01.000-0600"),
                ReadableDateTime.class);
        assertNotNull(date);
        assertEquals("1972-12-28T12:00:01.000-06:00", date.toString());
        assertEquals(dateTimeZone, date.getZone());

        // default behavior is to ignore the timezone in serialized data
        ReadableDateTime otherTzDate = mapper.readValue(q("1972-12-28T12:00:01.000-0700"), ReadableDateTime.class);
        assertEquals(dateTimeZone, otherTzDate.getZone());

        assertNull(mapper.readValue(q(""), ReadableDateTime.class));
    }

    @Test
    public void testDeserReadableDateTimeWithTimeZoneFromData() throws IOException {
        ObjectMapper mapper = mapperWithoutAdjust("GMT-6");
        ReadableDateTime date = mapper.readValue(q("2014-01-20T08:59:01.000-0500"),
                ReadableDateTime.class);
        assertEquals(DateTimeZone.forOffsetHours(-5), date.getZone());
    }

    @Test
    public void testDeserReadableDateTimeWithContextTZOverride() throws IOException {
        ObjectMapper mapper = mapperWithoutAdjust("UTC");
        ReadableDateTimeWithContextTZOverride date = mapper.readValue("{ \"time\" : \"2016-06-20T08:59:00.000+0300\"}",
                ReadableDateTimeWithContextTZOverride.class);
        DateTime expected = new DateTime(2016, 6, 20, 5, 59, DateTimeZone.forID("UTC"));
        assertEquals(expected, date.time);
    }

    @Test
    public void testDeserReadableDateTimeWithoutContextTZOverride() throws IOException {
        ReadableDateTimeWithoutContextTZOverride date = MAPPER
                .readerFor(ReadableDateTimeWithoutContextTZOverride.class)
                .with(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
                .readValue("{ \"time\" : \"2016-06-20T08:59:00.000+0300\"}");
        DateTime expected = new DateTime(2016, 6, 20, 8, 59, DateTimeZone.forOffsetHours(3));
        assertEquals(expected, date.time);
    }

    @Test
    public void test_enable_ADJUST_DATES_TO_CONTEXT_TIME_ZONE() throws Exception
    {
        Issue93Bean result = MAPPER.readerFor(Issue93Bean.class)
                .with(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
                .readValue("{\"jodaDateTime\":\"2017-01-01 01:01:01[Asia/Shanghai]\"}");
        assertEquals(new DateTime(2016, 12, 31, 17, 1, 1, DateTimeZone.UTC), result.jodaDateTime);
    }

    // [datatype-joda#194]: zone id suffix value must be adjusted to context
    // time zone (not default zone of format), same as offset value
    @Test
    public void test_enable_ADJUST_DATES_TO_CONTEXT_TIME_ZONE_nonUTC() throws Exception
    {
        final DateTimeZone taipei = DateTimeZone.forID("Asia/Taipei");
        final ObjectReader r = READER.with(taipei.toTimeZone())
                .with(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE);
        final DateTime exp = new DateTime(2020, 1, 1, 7, 0, 0, taipei);
        assertEquals(exp, r.readValue(q("2020-01-01T00:00:00.000+01:00")));
        assertEquals(exp, r.readValue(q("2020-01-01T00:00:00.000+01:00[Europe/Paris]")));
    }

    @Test
    public void test_disable_ADJUST_DATES_TO_CONTEXT_TIME_ZONE() throws Exception
    {
        ObjectMapper mapper = mapperWithoutAdjust("UTC");
        DateTime result = mapper.readValue("{\"jodaDateTime\":\"2017-01-01 01:01:01[Asia/Shanghai]\"}",
                Issue93Bean.class).jodaDateTime;

        DateTimeZone expTZ = DateTimeZone.forID("Asia/Shanghai");
        assertEquals(new DateTime(2017, 1, 1, 1, 1, 1, expTZ), result);
    }

    @Test
    public void testDeserFailsForMalformedZoneIdSuffix() throws Exception
    {
        // well-formed suffix is what we write, and still reads back:
        assertEquals(new DateTime(2017, 1, 1, 1, 1, 1, DateTimeZone.UTC),
                READER.readValue(q("2017-01-01T01:01:01.000Z[UTC]")));

        _verifyMalformedSuffix("2017-01-01T01:01:01.000Z[UTC]x",
                "unexpected content after closing ']'");
        _verifyMalformedSuffix("2017-01-01T01:01:01.000Z[UTC",
                "missing closing ']'");
    }

    // [datatype-joda#191]: edge cases of suffix detection
    @Test
    public void testZoneIdSuffixEdgeCases() throws Exception
    {
        final DateTime exp = new DateTime(2017, 1, 1, 1, 1, 1, DateTimeZone.UTC);
        // surrounding whitespace is trimmed, so still fine
        assertEquals(exp, READER.readValue(q("  2017-01-01T01:01:01.000Z[UTC]  ")));
        // '[' as the very last character
        _verifyMalformedSuffix("2017-01-01T01:01:01.000Z[", "missing closing ']'");
        // multiple bracketed sections, last one is not a valid zone id
        final String doc = "2017-01-01T01:01:01.000Z[UTC][x]";
        verifyInvalidFormat(MAPPER, q(doc), DateTime.class, doc, "Unknown DateTimeZone id 'x'");
    }

    // [datatype-joda#191]: invalid date/time with valid suffix must not leak
    //   raw IllegalArgumentException
    @Test
    public void testInvalidDateTimeBeforeZoneIdSuffix() throws Exception
    {
        for (String doc : new String[] {
                "x[UTC]",
                "2017-01-01T01:01:01.000Zjunk[UTC]"
        }) {
            verifyInvalidFormat(MAPPER, q(doc), DateTime.class, doc,
                    "Invalid date/time before DateTimeZone id suffix");
        }
    }

    // [datatype-joda#191]: same handling for all registered target types
    @Test
    public void testZoneIdSuffixForReadableTypes() throws Exception
    {
        final DateTime exp = new DateTime(2017, 1, 1, 1, 1, 1, DateTimeZone.UTC);
        final String valid = q("2017-01-01T01:01:01.000Z[UTC]");
        final String malformed = q("2017-01-01T01:01:01.000Z[UTC]x");

        assertEquals(exp, MAPPER.readValue(valid, ReadableInstant.class));
        assertEquals(exp, MAPPER.readValue(valid, ReadableDateTime.class));
        for (Class<?> type : new Class<?>[] { ReadableInstant.class, ReadableDateTime.class }) {
            verifyReadFails(InvalidFormatException.class, MAPPER, malformed, type,
                    "Malformed DateTimeZone id suffix");
        }
    }

    // [datatype-joda#191]: also as a bean property, not just root value
    @Test
    public void testMalformedZoneIdSuffixInBean() throws Exception
    {
        verifyReadFails(InvalidFormatException.class, MAPPER,
                a2q("{'time':'2017-01-01T01:01:01.000Z[UTC'}"),
                ReadableDateTimeWithoutContextTZOverride.class,
                "Malformed DateTimeZone id suffix", "missing closing ']'",
                // [datatype-joda#200]: Joda's own message included as well
                "is malformed at");
    }

    private void _verifyMalformedSuffix(String doc, String expMsg) throws Exception
    {
        verifyInvalidFormat(MAPPER, q(doc), DateTime.class, doc,
                "Malformed DateTimeZone id suffix", expMsg);
    }

    // [datatype-joda#191]: problem handler gets to deal with malformed suffix
    @Test
    public void testMalformedZoneIdSuffixWithProblemHandler() throws Exception
    {
        final DateTime fallback = new DateTime(0L, DateTimeZone.UTC);
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addHandler(new DeserializationProblemHandler() {
                    @Override
                    public Object handleWeirdStringValue(DeserializationContext ctxt,
                            Class<?> targetType, String valueToConvert, String failureMsg) {
                        return fallback;
                    }
                })
                .build();
        assertEquals(fallback, mapper.readValue(q("2017-01-01T01:01:01.000Z[UTC"),
                DateTime.class));
        // [datatype-joda#200]: as well as unknown zone id
        assertEquals(fallback, mapper.readValue(q("2017-01-01T01:01:01.000Z[Foo/Bar]"),
                DateTime.class));
    }

    // [datatype-joda#191]: custom patterns with literal brackets must still work
    @Test
    public void testZoneIdSuffixWithBracketPattern() throws Exception
    {
        BracketPatternBean input = new BracketPatternBean();
        input.value = new DateTime(2017, 1, 1, 10, 0, DateTimeZone.UTC);
        String json = MAPPER.writer()
                .with(DateTimeFeature.WRITE_DATES_WITH_ZONE_ID)
                .writeValueAsString(input);
        assertEquals(a2q("{'value':'2017-01-01[10][UTC]'}"), json);
        BracketPatternBean result = MAPPER.readValue(json, BracketPatternBean.class);
        assertEquals(input.value, result.value);
    }

    @Test
    public void testBracketPatternWithoutZoneIdSuffix() throws Exception
    {
        BracketInMiddlePatternBean input = new BracketInMiddlePatternBean();
        input.value = new DateTime(2017, 1, 1, 0, 0, DateTimeZone.UTC);
        String json = MAPPER.writeValueAsString(input);
        assertEquals(a2q("{'value':'2017[01]01'}"), json);
        BracketInMiddlePatternBean result = MAPPER.readValue(json, BracketInMiddlePatternBean.class);
        assertEquals(input.value, result.value);
    }

    // Value ending with literal bracket of custom pattern is not a zone id suffix
    @Test
    public void testBracketPatternValueWithZoneIdLikeContent() throws Exception
    {
        // "+01:00" is valid zone id, but here part of custom pattern
        BracketOffsetPatternBean result = MAPPER.readValue(
                a2q("{'value':'2017-01-01[+01:00]'}"), BracketOffsetPatternBean.class);
        assertEquals(new DateTime(2016, 12, 31, 23, 0, DateTimeZone.UTC).getMillis(),
                result.value.getMillis());
        // but invalid value still reported as failure of value before suffix
        verifyReadFails(InvalidFormatException.class, MAPPER, a2q("{'value':'2017-13-01[+01:00]'}"),
                BracketOffsetPatternBean.class, "Invalid date/time before DateTimeZone id suffix");
    }

    @Test
    public void testBracketPatternValueWithoutZoneIdSuffix() throws Exception
    {
        BracketPatternBean result = MAPPER.readValue(
                a2q("{'value':'2017-01-01[10]'}"), BracketPatternBean.class);
        assertEquals(new DateTime(2017, 1, 1, 10, 0, DateTimeZone.UTC), result.value);
        // but still fails for invalid value
        verifyReadFails(InvalidFormatException.class, MAPPER, a2q("{'value':'2017-01-01[xx]'}"),
                BracketPatternBean.class, "Unknown DateTimeZone id 'xx'");
        // including actual cause, if date/time itself is invalid
        verifyReadFails(InvalidFormatException.class, MAPPER, a2q("{'value':'2017-13-01[10]'}"),
                BracketPatternBean.class, "Unknown DateTimeZone id '10'",
                "Value 13 for monthOfYear must be in the range [1,12]");
    }

    // [datatype-joda#199]: edge-of-long timestamps
    @Test
    public void testDeserFromEdgeOfLongTimestamp() throws Exception
    {
        // valid in UTC (commonly used as "max value" marker)
        ObjectMapper mapper = mapperWithModule("UTC");
        DateTime dt = mapper.readValue(String.valueOf(Long.MAX_VALUE), DateTime.class);
        assertEquals(Long.MAX_VALUE, dt.getMillis());
        assertEquals(DateTimeZone.UTC, dt.getZone());
        dt = mapper.readValue(String.valueOf(Long.MIN_VALUE), DateTime.class);
        assertEquals(Long.MIN_VALUE, dt.getMillis());

        // but zone offset addition may overflow...
        final String max = String.valueOf(Long.MAX_VALUE);
        verifyInvalidFormat(mapperWithModule("Asia/Taipei"), max, DateTime.class, Long.MAX_VALUE,
                "Adding time zone offset caused overflow");
        // ... or Joda would silently drop zone
        verifyInvalidFormat(mapperWithModule("America/Los_Angeles"), max, DateTime.class, Long.MAX_VALUE,
                "Timestamp out of supported range for time zone 'America/Los_Angeles'");
    }

    // Joda accepts years one past supported range, but instant calculation
    // silently wraps around to the other end of the timeline on overflow
    @Test
    public void testDeserFailsForOverflowingYear() throws Exception
    {
        final ObjectMapper mapper = mapperWithModule("UTC");
        for (String value : new String[] {
                "292278994-12-31T00:00:00Z",
                "292278994-08-17T07:12:55.808Z",
                "-292275055-01-01T00:00:00Z",
                "-292275055-05-16T16:47:04.191Z",
                "292278994-365",
                "-292275055-W01-1",
                "292278994-12-31T00:00:00Z[UTC]",
        }) {
            verifyInvalidFormat(mapper, q(value), DateTime.class, value,
                    "instant out of supported range (overflow)");
        }
        // but edge-of-long values are still fine
        assertEquals(Long.MAX_VALUE, mapper.readValue(q("292278994-08-17T07:12:55.807Z"),
                DateTime.class).getMillis());
        assertEquals(Long.MIN_VALUE, mapper.readValue(q("-292275055-05-16T16:47:04.192Z"),
                DateTime.class).getMillis());
        final DateTime max = new DateTime(Long.MAX_VALUE, DateTimeZone.UTC);
        assertEquals(max, mapper.readValue(mapper.writeValueAsString(max), DateTime.class));
    }

    @Test
    public void testReadFromEmptyString() throws Exception
    {
        verifyReadFromEmptyString(DateTime.class);
    }

    @Test
    public void testDateTimeDeserFromTimestampWithoutAdjust() throws IOException
    {
        final TimeZone la = TimeZone.getTimeZone("America/Los_Angeles");
        // with adjustment (default), context zone is used
        DateTime dt = mapperWithModule(la).readValue("1238558582001", DateTime.class);
        assertEquals(1238558582001L, dt.getMillis());
        assertEquals(DateTimeZone.forID("America/Los_Angeles"), dt.getZone());
        // without, timestamp resolved as UTC
        ObjectMapper mapper = mapperWithoutAdjust(la);
        dt = mapper.readValue("1238558582001", DateTime.class);
        assertEquals(1238558582001L, dt.getMillis());
        assertEquals(DateTimeZone.UTC, dt.getZone());
    }

    @Test
    public void testDateTimeDeserFromTimestampWithoutAdjustAnnotation() throws IOException
    {
        ObjectMapper mapper = mapperWithModule("America/Los_Angeles");
        ReadableDateTimeWithoutContextTZOverride w = mapper.readValue(
                "{\"time\":1238558582001}", ReadableDateTimeWithoutContextTZOverride.class);
        assertEquals(1238558582001L, w.time.getMillis());
        assertEquals(DateTimeZone.UTC, w.time.getZone());
    }

    // Value without offset must be resolved using context time zone (and not
    // JVM default one) even if not adjusting values that include offset
    @Test
    public void testDateTimeDeserWithoutOffsetWithoutAdjust() throws IOException
    {
        for (String zoneId : new String[] { "Asia/Kolkata", "America/Los_Angeles" }) {
            final DateTimeZone tz = DateTimeZone.forID(zoneId);
            ObjectMapper mapper = mapperWithoutAdjust(tz.toTimeZone());
            assertEquals(new DateTime(2020, 1, 1, 0, 0, 0, tz),
                    mapper.readValue(q("2020-01-01T00:00:00"), DateTime.class));
            // but offset, if included, is retained
            assertEquals(new DateTime(2020, 1, 1, 0, 0, 0, DateTimeZone.forOffsetHours(3)),
                    mapper.readValue(q("2020-01-01T00:00:00+03:00"), DateTime.class));
            // and same with custom pattern
            Issue93Bean bean = mapper.readValue("{\"jodaDateTime\":\"2020-01-01 00:00:00\"}",
                    Issue93Bean.class);
            assertEquals(new DateTime(2020, 1, 1, 0, 0, 0, tz), bean.jodaDateTime);
        }
    }

    // Explicit zone of format wins over context time zone
    @Test
    public void testDateTimeDeserWithoutOffsetExplicitZoneWithoutAdjust() throws IOException
    {
        ObjectMapper mapper = mapperWithoutAdjust("America/Los_Angeles");
        ExplicitZoneBean bean = mapper.readValue("{\"value\":\"2020-01-01T00:00:00\"}",
                ExplicitZoneBean.class);
        assertEquals(new DateTime(2020, 1, 1, 0, 0, 0, DateTimeZone.forID("Asia/Tokyo")),
                bean.value);
    }

    // Zone id suffix is used for value without offset, regardless of context zone
    @Test
    public void testDateTimeDeserWithZoneIdSuffixWithoutAdjust() throws IOException
    {
        ObjectMapper mapper = mapperWithoutAdjust("America/Los_Angeles");
        Issue93Bean bean = mapper.readValue(
                "{\"jodaDateTime\":\"2017-01-01 01:01:01[Asia/Shanghai]\"}", Issue93Bean.class);
        assertEquals(new DateTime(2017, 1, 1, 1, 1, 1, DateTimeZone.forID("Asia/Shanghai")),
                bean.jodaDateTime);
    }

    // Context time zone same as JVM default one: no override needed, same result
    @Test
    public void testDateTimeDeserWithoutOffsetDefaultZoneWithoutAdjust() throws IOException
    {
        final DateTimeZone tz = DateTimeZone.getDefault();
        ObjectMapper mapper = mapperWithoutAdjust(tz.toTimeZone());
        assertEquals(new DateTime(2020, 1, 1, 0, 0, 0, tz),
                mapper.readValue(q("2020-01-01T00:00:00"), DateTime.class));
        assertEquals(new DateTime(2020, 1, 1, 0, 0, 0, DateTimeZone.forOffsetHours(3)),
                mapper.readValue(q("2020-01-01T00:00:00+03:00"), DateTime.class));
    }
}
