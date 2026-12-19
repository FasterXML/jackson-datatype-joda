package tools.jackson.datatype.joda.deser;

import org.joda.time.IllegalFieldValueException;
import org.joda.time.LocalDate;

import org.junit.jupiter.api.Test;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

// NOTE: `LocalDate` equality includes Chronology (UTC one for expected values)
public class LocalDateDeserTest extends JodaTestBase
{
    private final static ObjectMapper MAPPER = mapperWithModule();

    @Test
    public void testLocalDateDeser() throws Exception
    {
        // couple of acceptable formats, so:
        assertEquals(new LocalDate(2001, 5, 25), MAPPER.readValue("[2001,5,25]", LocalDate.class));
        assertEquals(new LocalDate(2001, 5, 25),
                MAPPER.readValue("[\"2001\",\"5\",\"25\"]", LocalDate.class));
        assertEquals(new LocalDate(2005, 7, 13), MAPPER.readValue(q("2005-07-13"), LocalDate.class));
        assertNull(MAPPER.readValue(q(""), LocalDate.class));
    }

    @Test
    public void testLocalDateDeserWithTimeZone() throws Exception
    {
        final String trickyInstant = "1238558582001";

        // MAPPER is using default TimeZone (GMT)
        assertEquals(new LocalDate(2009, 4, 1), MAPPER.readValue(trickyInstant, LocalDate.class));

        ObjectMapper mapper = mapperWithModule("America/Los_Angeles");
        assertEquals(new LocalDate(2001, 5, 25), mapper.readValue("[2001,5,25]", LocalDate.class));
        assertEquals(new LocalDate(2009, 3, 31), mapper.readValue(trickyInstant, LocalDate.class));
        // but without adjustment, timestamp resolved as UTC
        assertEquals(new LocalDate(2009, 4, 1),
                mapperWithoutAdjust("America/Los_Angeles").readValue(trickyInstant, LocalDate.class));

        mapper = mapperWithModule("Asia/Taipei");
        assertEquals(new LocalDate(2005, 7, 13), mapper.readValue(q("2005-07-13"), LocalDate.class));
        assertNull(mapper.readValue(q(""), LocalDate.class));
    }

    // Edge-of-long timestamp with non-UTC time zone makes Joda's zone offset
    // addition overflow: must be reported, not escape as raw `ArithmeticException`
    @Test
    public void testLocalDateDeserFailsForOverflowingTimestamp() throws Exception
    {
        verifyInvalidFormat(mapperWithModule("Asia/Taipei"), String.valueOf(Long.MAX_VALUE),
                LocalDate.class, Long.MAX_VALUE, "Adding time zone offset caused overflow");
        // and from the other end, with a negative-offset zone
        verifyInvalidFormat(mapperWithModule("America/Los_Angeles"), String.valueOf(Long.MIN_VALUE),
                LocalDate.class, Long.MIN_VALUE, "Adding time zone offset caused overflow");
    }

    // Edge-of-long timestamp for which offset addition does not overflow, but
    // local instant falls outside of supported year range (Joda would silently
    // accept, possibly wrapping around): must be reported
    @Test
    public void testLocalDateDeserFailsForOutOfRangeTimestamp() throws Exception
    {
        _verifyOutOfRangeTimestamp(MAPPER, Long.MAX_VALUE);
        _verifyOutOfRangeTimestamp(MAPPER, Long.MIN_VALUE);
        _verifyOutOfRangeTimestamp(mapperWithModule("Asia/Taipei"), Long.MIN_VALUE);
        _verifyOutOfRangeTimestamp(mapperWithModule("America/Los_Angeles"), Long.MAX_VALUE);
    }

    private void _verifyOutOfRangeTimestamp(ObjectMapper mapper, long ts) throws Exception
    {
        final String text = String.valueOf(ts);
        verifyInvalidFormat(mapper, text, LocalDate.class, ts, "for year must be in the range");
        // and same for "timestamp as String" from textual formats (like XML, CSV):
        // reported with original String value
        try (JsonParser p = new UntypedScalarsParser(mapper.createParser(q(text)))) {
            InvalidFormatException e = assertThrows(InvalidFormatException.class,
                    () -> mapper.readValue(p, LocalDate.class));
            verifyException(e, "for year must be in the range");
            assertEquals(text, e.getValue());
        }
    }

    // String and Array values with year outside of supported range must be
    // reported: Joda would silently wrap around to the other end of the range
    @Test
    public void testLocalDateDeserFailsForOutOfRangeYear() throws Exception
    {
        // these used to be read as 292278994-01-01 and -292275055-12-31
        for (String value : new String[] { "-292275055-01-01", "292278994-12-31",
                "292278994-01-01" }) {
            verifyInvalidFormat(MAPPER, q(value), LocalDate.class, value,
                    "for year must be in the range");
        }
        // Years far outside the range could wrap around multiple times
        for (String value : new String[] { "600000000-01-01", "999999999-01-01",
                "-999999999-01-01", "-600000000-06-15" }) {
            verifyInvalidFormat(MAPPER, q(value), LocalDate.class, value);
        }
        // ... and similarly for Array: used to be read as -292275055-05-16
        InvalidFormatException e = verifyReadFails(InvalidFormatException.class,
                MAPPER, "[-292275055,1,1]", LocalDate.class,
                "Value -292275055 for year must be in the range");
        assertInstanceOf(IllegalFieldValueException.class, e.getCause());

        // but values at the ends of the range are fine
        assertEquals(new LocalDate(292278993, 12, 31),
                MAPPER.readValue(q("292278993-12-31"), LocalDate.class));
        assertEquals(new LocalDate(-292275054, 1, 1),
                MAPPER.readValue(q("-292275054-01-01"), LocalDate.class));
        assertEquals(new LocalDate(292278993, 12, 31),
                MAPPER.readValue("[292278993,12,31]", LocalDate.class));
    }

    @Test
    public void testLocalDateDeserWithTypeInfo() throws Exception
    {
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addMixIn(LocalDate.class, MixinForPolymorphism.class)
                .build();
        assertEquals(new LocalDate(2001, 5, 25),
                mapper.readValue("[\"org.joda.time.LocalDate\",[2001,5,25]]", LocalDate.class));
        assertEquals(new LocalDate(2005, 7, 13),
                mapper.readValue("[\"org.joda.time.LocalDate\",\"2005-07-13\"]", LocalDate.class));
    }

    @Test
    public void testLocalDateDeserFailsForInvalidArray() throws Exception
    {
        for (String doc : new String[] { "[]", "[2001]", "[2001,5]" }) {
            verifyReadFails(MismatchedInputException.class, MAPPER, doc, LocalDate.class,
                    "expected 3 int values for LocalDate");
        }
        InvalidFormatException e = verifyReadFails(InvalidFormatException.class,
                MAPPER, "[2001,2,30]", LocalDate.class,
                "Value 30 for dayOfMonth must be in the range [1,28]");
        assertInstanceOf(IllegalFieldValueException.class, e.getCause());
        verifyReadFails(MismatchedInputException.class, MAPPER, "[2001,null,30]", LocalDate.class,
                "Cannot coerce `null` to `int` for element #2 of `org.joda.time.LocalDate` Array value");
    }

    // Should allow `DeserializationProblemHandler` to provide replacement value
    @Test
    public void testLocalDateDeserInvalidArrayValueWithProblemHandler() throws Exception
    {
        final LocalDate fallback = new LocalDate(1970, 1, 1);
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addHandler(new DeserializationProblemHandler() {
                    @Override
                    public Object handleWeirdNumberValue(DeserializationContext ctxt,
                            Class<?> targetType, Number valueToConvert, String failureMsg) {
                        return fallback;
                    }
                })
                .build();
        assertEquals(fallback, mapper.readValue("[2001,13,1]", LocalDate.class));
    }
}
