package tools.jackson.datatype.joda.deser;

import org.joda.time.DateTimeZone;
import org.joda.time.LocalDateTime;
import org.joda.time.format.ISODateTimeFormat;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.datatype.joda.JodaTestBase;
import tools.jackson.datatype.joda.cfg.JacksonJodaDateFormat;

import static org.junit.jupiter.api.Assertions.*;

// NOTE: `LocalDateTime` equality includes Chronology (UTC one for expected values)
public class LocalDateTimeDeserTest extends JodaTestBase
{
    private final static ObjectMapper MAPPER = mapperWithModule();

    @Test
    public void testLocalDateTimeDeser() throws Exception
    {
        // couple of acceptable formats again:
        assertEquals(new LocalDateTime(2001, 5, 25, 10, 15, 30, 37),
                MAPPER.readValue("[2001,5,25,10,15,30,37]", LocalDateTime.class));
        // including parts as Strings
        assertEquals(new LocalDateTime(2001, 5, 25, 10, 15, 30, 7), MAPPER.readValue(
                "[\"2001\",\"5\",\"25\",\"10\",\"15\",\"30\",\"7\"]", LocalDateTime.class));
        assertEquals(new LocalDateTime(2007, 6, 30, 8, 34, 9, 1),
                MAPPER.readValue(q("2007-06-30T08:34:09.001"), LocalDateTime.class));
        assertNull(MAPPER.readValue(q(""), LocalDateTime.class));
    }

    @Test
    public void testLocalDateTimeDeserWithTimeZone() throws Exception
    {
        final String trickyInstant = "1238558582001";

        // MAPPER is using default TimeZone (GMT)
        assertEquals(new LocalDateTime(2009, 4, 1, 4, 3, 2, 1),
                MAPPER.readValue(trickyInstant, LocalDateTime.class));

        ObjectMapper mapper = mapperWithModule("America/Los_Angeles");
        assertEquals(new LocalDateTime(2001, 5, 25, 10, 15, 30, 37),
                mapper.readValue("[2001,5,25,10,15,30,37]", LocalDateTime.class));
        assertEquals(new LocalDateTime(2009, 3, 31, 21, 3, 2, 1),
                mapper.readValue(trickyInstant, LocalDateTime.class));
        // but without adjustment, timestamp resolved as UTC
        assertEquals(new LocalDateTime(2009, 4, 1, 4, 3, 2, 1),
                mapperWithoutAdjust("America/Los_Angeles").readValue(trickyInstant, LocalDateTime.class));

        mapper = mapperWithModule("Asia/Taipei");
        assertEquals(new LocalDateTime(2007, 6, 30, 8, 34, 9, 1),
                mapper.readValue(q("2007-06-30T08:34:09.001"), LocalDateTime.class));
        assertNull(mapper.readValue(q(""), LocalDateTime.class));
    }

    // Edge-of-long timestamp with non-UTC time zone makes Joda's zone offset
    // addition overflow: must be reported, not escape as raw `ArithmeticException`
    @Test
    public void testLocalDateTimeDeserFailsForOverflowingTimestamp() throws Exception
    {
        verifyInvalidFormat(mapperWithModule("Asia/Taipei"), String.valueOf(Long.MAX_VALUE),
                LocalDateTime.class, Long.MAX_VALUE, "Adding time zone offset caused overflow");
        // and from the other end, with a negative-offset zone
        verifyInvalidFormat(mapperWithModule("America/Los_Angeles"), String.valueOf(Long.MIN_VALUE),
                LocalDateTime.class, Long.MIN_VALUE, "Adding time zone offset caused overflow");
    }

    // Edge-of-long timestamp for which offset addition does not overflow, but
    // local instant falls outside of supported year range (Joda would silently
    // accept, possibly wrapping around): must be reported
    @Test
    public void testLocalDateTimeDeserFailsForOutOfRangeTimestamp() throws Exception
    {
        _verifyOutOfRangeTimestamp(MAPPER, Long.MAX_VALUE);
        _verifyOutOfRangeTimestamp(MAPPER, Long.MIN_VALUE);
        _verifyOutOfRangeTimestamp(mapperWithModule("Asia/Taipei"), Long.MIN_VALUE);
        _verifyOutOfRangeTimestamp(mapperWithModule("America/Los_Angeles"), Long.MAX_VALUE);
    }

    private void _verifyOutOfRangeTimestamp(ObjectMapper mapper, long ts) throws Exception
    {
        final String text = String.valueOf(ts);
        verifyInvalidFormat(mapper, text, LocalDateTime.class, ts, "for year must be in the range");
        // and same for "timestamp as String" from textual formats (like XML, CSV):
        // reported with original String value
        try (JsonParser p = new UntypedScalarsParser(mapper.createParser(q(text)))) {
            InvalidFormatException e = assertThrows(InvalidFormatException.class,
                    () -> mapper.readValue(p, LocalDateTime.class));
            verifyException(e, "for year must be in the range");
            assertEquals(text, e.getValue());
        }
    }

    // String and Array values with year outside of supported range must be
    // reported: Joda would silently wrap around to the other end of the range
    // (or produce value that cannot be printed)
    @Test
    public void testLocalDateTimeDeserFailsForOutOfRangeYear() throws Exception
    {
        for (String value : new String[] { "-292275055-01-01T00:00:00",
                "292278994-12-31T00:00:00", "292278994-01-01T00:00:00" }) {
            verifyInvalidFormat(MAPPER, q(value), LocalDateTime.class, value,
                    "for year must be in the range");
        }
        // Years far outside the range could wrap around multiple times
        for (String value : new String[] { "600000000-01-01T00:00:00", "999999999-01-01T12:00:00",
                "-999999999-01-01T00:00:00", "-600000000-06-15T00:00:00" }) {
            verifyInvalidFormat(MAPPER, q(value), LocalDateTime.class, value);
        }
        verifyReadFails(InvalidFormatException.class, MAPPER, "[292278994,1,1,0,0,0]",
                LocalDateTime.class, "Value 292278994 for year must be in the range");
        // but values at the ends of the range are fine
        assertEquals(new LocalDateTime(292278993, 12, 31, 23, 59, 59, 999),
                MAPPER.readValue(q("292278993-12-31T23:59:59.999"), LocalDateTime.class));
        assertEquals(new LocalDateTime(-292275054, 1, 1, 0, 0, 0, 0),
                MAPPER.readValue("[-292275054,1,1,0,0,0]", LocalDateTime.class));
    }

    // Partial JSON Array must be reported, not quietly read as `null`
    @Test
    public void testLocalDateTimeDeserFailsForPartialArray() throws Exception
    {
        // milliseconds are optional, so 6 ints is the shortest accepted form:
        assertEquals(new LocalDateTime(2001, 5, 25, 10, 15, 30),
                MAPPER.readValue("[2001,5,25,10,15,30]", LocalDateTime.class));

        for (String doc : new String[] {
                "[]", "[2001]", "[2001,5]", "[2001,5,25]", "[2001,5,25,10]", "[2001,5,25,10,15]"
        }) {
            verifyReadFails(MismatchedInputException.class, MAPPER, doc, LocalDateTime.class,
                    "expected 6 or 7 int values for LocalDateTime");
        }
    }

    @Test
    public void testLocalDateTimeDeserFailsForInvalidArrayElement() throws Exception
    {
        // invalid value for a required field, or for optional milliseconds
        for (String doc : new String[] {
                "[2001,\"x\",25,10,15,30]", "[2001,5,25,10,15,30,\"x\"]"
        }) {
            verifyReadFails(InvalidFormatException.class, MAPPER, doc, LocalDateTime.class,
                    "not a valid `int` value");
        }

        // `null` (or empty String) not accepted (by default) either
        verifyReadFails(MismatchedInputException.class, MAPPER, "[2001,5,null,10,15,30]", LocalDateTime.class,
                "Cannot coerce `null` to `int` for element #3 of `org.joda.time.LocalDateTime` Array value");
        verifyReadFails(MismatchedInputException.class, MAPPER, "[2001,\"\",25,10,15,30]", LocalDateTime.class,
                "Cannot coerce empty String (\"\") to `int` for element #2 of `org.joda.time.LocalDateTime` Array value");
        // nor out-of-range values
        verifyInvalidFormat(MAPPER, "[2001,13,25,10,15,30]", LocalDateTime.class, 13,
                "Value 13 for monthOfYear must be in the range [1,12]");
        // nor more than 7 values
        verifyReadFails(MismatchedInputException.class, MAPPER, "[2001,5,25,10,15,30,1,2]", LocalDateTime.class,
                "after LocalDateTime ints");
    }

    @Test
    public void testLocalDateTimeDeserFloatsWithoutFloatAsInt() throws Exception
    {
        final ObjectMapper mapper = mapperWithModuleBuilder()
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .build();
        for (String doc : new String[] {
                "[2001.5,5,25,10,15,30]", "[2001,5,25,10,15,30,999.9]"
        }) {
            verifyReadFails(InvalidFormatException.class, mapper, doc, LocalDateTime.class,
                    "Cannot coerce Floating-point value");
        }
    }

    @Test
    public void testLocalDateTimeDeserWithTypeInfo() throws Exception
    {
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addMixIn(LocalDateTime.class, MixinForPolymorphism.class)
                .build();
        assertEquals(new LocalDateTime(2001, 5, 25, 10, 15, 30, 37), mapper.readValue(
                "[\"org.joda.time.LocalDateTime\",[2001,5,25,10,15,30,37]]", LocalDateTime.class));
        assertEquals(new LocalDateTime(2007, 6, 30, 8, 34, 9, 1), mapper.readValue(
                "[\"org.joda.time.LocalDateTime\",\"2007-06-30T08:34:09.001\"]", LocalDateTime.class));
    }

    @Test
    public void testLocalDateTimeDeserWithFormatTimeZoneSameAsDefault() throws Exception
    {
        // Default format whose (non-explicit) zone is the same as the configured one:
        // mimics default formats (that use JVM default zone) without depending on JVM zone.
        // Configured zone must still be considered explicit and win over context zone (UTC)
        final DateTimeZone taipei = DateTimeZone.forID("Asia/Taipei");
        JacksonJodaDateFormat fmt = new JacksonJodaDateFormat(
                ISODateTimeFormat.localDateOptionalTimeParser().withZone(taipei));
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addModule(new SimpleModule()
                        .addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(fmt)))
                .withConfigOverride(LocalDateTime.class,
                        o -> o.setFormat(JsonFormat.Value.empty().withTimeZone(taipei.toTimeZone())))
                .build();
        assertEquals(new LocalDateTime(2009, 4, 1, 12, 3, 2, 1),
                mapper.readValue("1238558582001", LocalDateTime.class));
    }
}
