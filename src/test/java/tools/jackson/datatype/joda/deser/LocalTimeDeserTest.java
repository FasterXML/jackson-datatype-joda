package tools.jackson.datatype.joda.deser;

import org.joda.time.DateTimeZone;
import org.joda.time.LocalTime;
import org.joda.time.format.ISODateTimeFormat;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.datatype.joda.JodaTestBase;
import tools.jackson.datatype.joda.cfg.JacksonJodaDateFormat;

import static org.junit.jupiter.api.Assertions.*;

public class LocalTimeDeserTest extends JodaTestBase
{
    static class LocalTimeAsTimestamp {
        @JsonFormat(timezone = "America/Los_Angeles")
        public LocalTime value;
    }

    static class LocalTimeTaipei {
        @JsonFormat(timezone = "Asia/Taipei")
        public LocalTime value;
    }

    static class LocalTimeNoAdjust {
        @JsonFormat(without = JsonFormat.Feature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
        public LocalTime value;
    }

    private final static ObjectMapper MAPPER = mapperWithModule();

    // 2009-04-01T04:03:02.001Z
    private final static String TIMESTAMP = "1238558582001";
    private final static LocalTime TIME_UTC = new LocalTime(4, 3, 2, 1);
    private final static LocalTime TIME_LA = new LocalTime(21, 3, 2, 1);
    private final static LocalTime TIME_TAIPEI = new LocalTime(12, 3, 2, 1);

    @Test
    public void testLocalTimeDeser() throws Exception
    {
        // couple of acceptable formats, so:
        assertEquals(new LocalTime(23, 59, 1, 222),
                MAPPER.readValue("[23,59,1,222]", LocalTime.class));
        assertEquals(new LocalTime(23, 59, 1, 222),
                MAPPER.readValue("[\"23\",\"59\",\"1\",\"222\"]", LocalTime.class));
        assertEquals(new LocalTime(13, 45, 22), MAPPER.readValue(q("13:45:22"), LocalTime.class));
        assertNull(MAPPER.readValue(q(""), LocalTime.class));
    }

    // Partial or malformed JSON Array must be reported with a clear message
    @Test
    public void testLocalTimeDeserFailsForInvalidArray() throws Exception
    {
        for (String doc : new String[] { "[]", "[23]", "[23,59]" }) {
            verifyReadFails(MismatchedInputException.class, MAPPER, doc, LocalTime.class,
                    "expected 3 or 4 int values for LocalTime");
        }
        verifyReadFails(InvalidFormatException.class, MAPPER, "[23,59,1,\"x\"]", LocalTime.class,
                "not a valid `int` value");
        verifyReadFails(MismatchedInputException.class, MAPPER, "[23,59,1,222,1]", LocalTime.class,
                "after LocalTime ints");
        verifyReadFails(InvalidFormatException.class, MAPPER, "[24,59,1]", LocalTime.class,
                "Value 24 for hourOfDay must be in the range [0,23]");
    }

    @Test
    public void testLocalTimeDeserWithTimeZone() throws Exception
    {
        // MAPPER is using default TimeZone (GMT)
        _verifyTimestamp(MAPPER, TIMESTAMP, TIME_UTC);
        _verifyTimestamp(mapperWithModule("America/Los_Angeles"), TIMESTAMP, TIME_LA);
        _verifyTimestamp(mapperWithModule("Asia/Taipei"), TIMESTAMP, TIME_TAIPEI);
    }

    // Edge-of-long timestamp with non-UTC time zone makes Joda's zone offset
    // addition overflow: must be reported, not escape as raw `ArithmeticException`
    @Test
    public void testLocalTimeDeserFailsForOverflowingTimestamp() throws Exception
    {
        verifyInvalidFormat(mapperWithModule("Asia/Taipei"), String.valueOf(Long.MAX_VALUE),
                LocalTime.class, Long.MAX_VALUE, "Adding time zone offset caused overflow");
        // and from the other end, with a negative-offset zone
        verifyInvalidFormat(mapperWithModule("America/Los_Angeles"), String.valueOf(Long.MIN_VALUE),
                LocalTime.class, Long.MIN_VALUE, "Adding time zone offset caused overflow");
    }

    // Edge-of-long timestamp for which offset addition does not overflow: valid
    // for LocalTime (no year component; Joda computes time of day correctly)
    @Test
    public void testLocalTimeDeserFromEdgeOfLongTimestamp() throws Exception
    {
        final String max = String.valueOf(Long.MAX_VALUE);
        final String min = String.valueOf(Long.MIN_VALUE);
        _verifyTimestamp(MAPPER, max, new LocalTime(7, 12, 55, 807));
        _verifyTimestamp(MAPPER, min, new LocalTime(16, 47, 4, 192));
        _verifyTimestamp(mapperWithModule("Asia/Taipei"), min, new LocalTime(0, 53, 4, 192));
        _verifyTimestamp(mapperWithModule("America/Los_Angeles"), max, new LocalTime(0, 12, 55, 807));
    }

    private void _verifyTimestamp(ObjectMapper mapper, String ts, LocalTime exp) throws Exception
    {
        assertEquals(exp, mapper.readValue(ts, LocalTime.class));
        // and same for "timestamp as String" from textual formats (like XML, CSV)
        try (JsonParser p = new UntypedScalarsParser(mapper.createParser(q(ts)))) {
            assertEquals(exp, mapper.readValue(p, LocalTime.class));
        }
    }

    // `@JsonFormat.timezone` has to win over the context one (UTC or not)
    @Test
    public void testLocalTimeDeserWithFormatTimeZone() throws Exception
    {
        final String json = a2q("{'value':"+TIMESTAMP+"}");
        assertEquals(TIME_LA, MAPPER.readValue(json, LocalTimeAsTimestamp.class).value);
        assertEquals(TIME_LA, mapperWithModule("Asia/Taipei")
                .readValue(json, LocalTimeAsTimestamp.class).value);
    }

    // Context zone must not be applied if adjustment is disabled: resolved as UTC
    @Test
    public void testLocalTimeDeserWithoutAdjustToContextTimeZone() throws Exception
    {
        assertEquals(TIME_UTC, mapperWithModule("Asia/Taipei")
                .readValue(a2q("{'value':"+TIMESTAMP+"}"), LocalTimeNoAdjust.class).value);
        // and same if disabled globally
        assertEquals(TIME_UTC, mapperWithoutAdjust("Asia/Taipei")
                .readValue(TIMESTAMP, LocalTime.class));
    }

    @Test
    public void testLocalTimeDeserWithTypeInfo() throws Exception
    {
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addMixIn(LocalTime.class, MixinForPolymorphism.class)
                .build();
        assertEquals(new LocalTime(23, 59, 1, 10),
                mapper.readValue("[\"org.joda.time.LocalTime\",[23,59,1,10]]", LocalTime.class));
        assertEquals(new LocalTime(13, 45, 22),
                mapper.readValue("[\"org.joda.time.LocalTime\",\"13:45:22\"]", LocalTime.class));
    }

    @Test
    public void testLocalTimeDeserWithFormatTimeZoneSameAsDefault() throws Exception
    {
        // Default format whose (non-explicit) zone is the same as the annotation's:
        // mimics default formats (that use JVM default zone) without depending on JVM zone.
        // Annotation zone must still be considered explicit and win over context zone (UTC)
        JacksonJodaDateFormat fmt = new JacksonJodaDateFormat(
                ISODateTimeFormat.localTimeParser().withZone(DateTimeZone.forID("Asia/Taipei")));
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addModule(new SimpleModule()
                        .addDeserializer(LocalTime.class, new LocalTimeDeserializer(fmt)))
                .build();
        assertEquals(TIME_TAIPEI, mapper.readValue(
                a2q("{'value':"+TIMESTAMP+"}"), LocalTimeTaipei.class).value);
    }
}
