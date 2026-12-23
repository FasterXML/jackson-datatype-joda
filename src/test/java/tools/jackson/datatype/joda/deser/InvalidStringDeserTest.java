package tools.jackson.datatype.joda.deser;

import java.util.Map;

import org.joda.time.*;
import org.joda.time.format.DateTimeFormatter;
import org.joda.time.format.DateTimeParser;
import org.joda.time.format.DateTimeParserBucket;

import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.datatype.joda.JodaTestBase;
import tools.jackson.datatype.joda.cfg.JacksonJodaDateFormat;
import tools.jackson.datatype.joda.deser.key.LocalDateKeyDeserializer;

import static org.junit.jupiter.api.Assertions.*;

// [datatype-joda#195]: invalid String values must fail with
// `InvalidFormatException`, not raw Joda `IllegalArgumentException`
public class InvalidStringDeserTest extends JodaTestBase
{
    private final static ObjectMapper MAPPER = mapperWithModule();

    private final static String FAIL_MSG = "test overflow";

    static class OverflowingParser implements DateTimeParser {
        @Override
        public int estimateParsedLength() { return 1; }

        @Override
        public int parseInto(DateTimeParserBucket bucket, String text, int position) {
            throw new ArithmeticException(FAIL_MSG);
        }
    }

    static class OverflowingKeyDeserializer extends LocalDateKeyDeserializer {
        @Override
        protected LocalDate deserialize(String key, DeserializationContext ctxt) {
            return _parseKey(ctxt, LocalDate.class, key, k -> {
                throw new ArithmeticException(FAIL_MSG);
            });
        }
    }

    private final static JacksonJodaDateFormat OVERFLOWING_FORMAT =
            new JacksonJodaDateFormat(new DateTimeFormatter(null, new OverflowingParser()));

    @SuppressWarnings("unchecked")
    private final static ObjectMapper OVERFLOWING_MAPPER = JsonMapper.builder()
            .addModule(new SimpleModule()
                    .addDeserializer(DateTime.class,
                            (ValueDeserializer<DateTime>) (ValueDeserializer<?>)
                            new DateTimeDeserializer(DateTime.class, OVERFLOWING_FORMAT))
                    .addDeserializer(Instant.class, new InstantDeserializer(OVERFLOWING_FORMAT))
                    .addDeserializer(LocalDate.class, new LocalDateDeserializer(OVERFLOWING_FORMAT))
                    .addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(OVERFLOWING_FORMAT))
                    .addDeserializer(LocalTime.class, new LocalTimeDeserializer(OVERFLOWING_FORMAT))
                    .addDeserializer(MonthDay.class, new MonthDayDeserializer(OVERFLOWING_FORMAT))
                    .addDeserializer(YearMonth.class, new YearMonthDeserializer(OVERFLOWING_FORMAT))
                    .addKeyDeserializer(LocalDate.class, new OverflowingKeyDeserializer()))
            .build();

    @Test
    public void testLocalDate() throws Exception
    {
        _verifyInvalid(LocalDate.class, "2001-13-01",
                "Value 13 for monthOfYear must be in the range [1,12]");
        _verifyInvalid(LocalDate.class, "garbage", "Invalid format");
    }

    @Test
    public void testLocalDateTime() throws Exception
    {
        _verifyInvalid(LocalDateTime.class, "2001-05-25T25:00:00",
                "Value 25 for hourOfDay must be in the range [0,23]");
        _verifyInvalid(LocalDateTime.class, "garbage", "Invalid format");
    }

    @Test
    public void testLocalTime() throws Exception
    {
        _verifyInvalid(LocalTime.class, "25:00",
                "Value 25 for hourOfDay must be in the range [0,23]");
        _verifyInvalid(LocalTime.class, "garbage", "Invalid format");
    }

    @Test
    public void testDateTime() throws Exception
    {
        _verifyInvalid(DateTime.class, "2001-13-01",
                "Value 13 for monthOfYear must be in the range [1,12]");
        _verifyInvalid(DateTime.class, "garbage", "Invalid format");
    }

    @Test
    public void testOtherTypes() throws Exception
    {
        _verifyInvalid(Instant.class, "2001-13-01T00:00:00Z",
                "Value 13 for monthOfYear must be in the range [1,12]");
        _verifyInvalid(YearMonth.class, "2001-13",
                "Value 13 for monthOfYear must be in the range [1,12]");
        _verifyInvalid(MonthDay.class, "--02-30",
                "Value 30 for dayOfMonth must be in the range [1,29]");
    }

    @Test
    public void testIntervalDurationTimeZone() throws Exception
    {
        _verifyInvalid(Interval.class, "2001-13-01T00:00:00Z/2002-01-01T00:00:00Z",
                "Value 13 for monthOfYear must be in the range [1,12]");
        // end before start
        _verifyInvalid(Interval.class, "200-100",
                "The end instant must be greater than the start instant");
        _verifyInvalid(Duration.class, "garbage", "Invalid format");
        // years/months cannot be converted to Duration
        _verifyInvalid(Duration.class, "P1Y", "Invalid Duration value");
        _verifyInvalid(DateTimeZone.class, "Not/AZone", "not recognised");
        verifyInvalidFormat(MAPPER, "99", DateTimeZone.class, 99,
                "Cannot deserialize value of type `org.joda.time.DateTimeZone` from number 99");
    }

    @Test
    public void testMapKeys() throws Exception
    {
        _verifyInvalidKey(new TypeReference<Map<LocalDate, Integer>>() { },
                LocalDate.class, "2001-13-01",
                "Value 13 for monthOfYear must be in the range [1,12]");
        _verifyInvalidKey(new TypeReference<Map<LocalDateTime, Integer>>() { },
                LocalDateTime.class, "2001-05-25T25:00:00",
                "Value 25 for hourOfDay must be in the range [0,23]");
        _verifyInvalidKey(new TypeReference<Map<LocalTime, Integer>>() { },
                LocalTime.class, "25:00",
                "Value 25 for hourOfDay must be in the range [0,23]");
        _verifyInvalidKey(new TypeReference<Map<DateTime, Integer>>() { },
                DateTime.class, "garbage", "Invalid format");
        _verifyInvalidKey(new TypeReference<Map<Duration, Integer>>() { },
                Duration.class, "P1Y", "Invalid Duration value");
    }

    // [datatype-joda#225]: empty key is reported like any other invalid key,
    // instead of being deserialized as a `null` key
    @Test
    public void testEmptyMapKeys() throws Exception
    {
        final String expMsg = "from String \"\"";
        _verifyInvalidKey(new TypeReference<Map<DateTime, Integer>>() { },
                DateTime.class, "", expMsg);
        _verifyInvalidKey(new TypeReference<Map<LocalDate, Integer>>() { },
                LocalDate.class, "", expMsg);
        _verifyInvalidKey(new TypeReference<Map<LocalDateTime, Integer>>() { },
                LocalDateTime.class, "", expMsg);
        _verifyInvalidKey(new TypeReference<Map<LocalTime, Integer>>() { },
                LocalTime.class, "", expMsg);
        _verifyInvalidKey(new TypeReference<Map<Duration, Integer>>() { },
                Duration.class, "", expMsg);
        _verifyInvalidKey(new TypeReference<Map<Period, Integer>>() { },
                Period.class, "", expMsg);
    }

    @Test
    public void testAsProperty() throws Exception
    {
        InvalidFormatException e = assertThrows(InvalidFormatException.class,
                () -> MAPPER.readValue(a2q("{'date':'2001-13-01'}"),
                        new TypeReference<Map<String, LocalDate>>() { }));
        assertEquals("2001-13-01", e.getValue());
        assertEquals(LocalDate.class, e.getTargetType());
        assertEquals("date", e.getPath().get(0).getPropertyName());
    }

    // Should allow `DeserializationProblemHandler` to provide replacement value
    @Test
    public void testWithProblemHandler() throws Exception
    {
        final LocalDate fallback = new LocalDate(1970, 1, 1);
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addHandler(new DeserializationProblemHandler() {
                    @Override
                    public Object handleWeirdStringValue(DeserializationContext ctxt,
                            Class<?> targetType, String valueToConvert, String failureMsg) {
                        if (targetType == LocalDate.class) {
                            return fallback;
                        }
                        return NOT_HANDLED;
                    }
                })
                .build();
        assertEquals(fallback, mapper.readValue(q("2001-13-01"), LocalDate.class));
        // but other types not handled
        verifyReadFails(InvalidFormatException.class, mapper, q("25:00"), LocalTime.class,
                "Value 25 for hourOfDay must be in the range [0,23]");
    }

    // Joda exception retained as cause (for String, timestamp and Array values)
    @Test
    public void testJodaExceptionRetainedAsCause() throws Exception
    {
        for (String doc : new String[] { q("2019-02-30"), "[2019,2,30]",
                String.valueOf(Long.MAX_VALUE) }) {
            InvalidFormatException e = verifyReadFails(InvalidFormatException.class,
                    MAPPER, doc, LocalDate.class);
            assertInstanceOf(IllegalArgumentException.class, e.getCause(), "For: "+doc);
        }
    }

    // ... but not added to exception thrown by problem handler, if explicitly
    // constructed without cause
    @Test
    public void testProblemHandlerExceptionWithNullCause() throws Exception
    {
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addHandler(new DeserializationProblemHandler() {
                    @Override
                    public Object handleWeirdStringValue(DeserializationContext ctxt,
                            Class<?> targetType, String valueToConvert, String failureMsg)
                    {
                        throw DatabindException.from(ctxt.getParser(), "Handler failure", (Throwable) null);
                    }
                })
                .build();
        assertNull(verifyReadFails(DatabindException.class, mapper, q("2019-02-30"),
                LocalDate.class, "Handler failure").getCause());
    }

    /*
    /**********************************************************************
    /* Test methods, `ArithmeticException` from Joda [datatype-joda#200]
    /* (must also be reported as `InvalidFormatException`, not leaked as is. Since
    /* default ISO parsers do not throw it for any input, a custom parser that
    /* always throws is used)
    /**********************************************************************
     */

    @Test
    public void testOverflowForValues() throws Exception
    {
        _verifyInvalid(OVERFLOWING_MAPPER, DateTime.class, "2020-01-01", FAIL_MSG);
        _verifyInvalid(OVERFLOWING_MAPPER, Instant.class, "2020-01-01", FAIL_MSG);
        _verifyInvalid(OVERFLOWING_MAPPER, LocalDate.class, "2020-01-01", FAIL_MSG);
        _verifyInvalid(OVERFLOWING_MAPPER, LocalDateTime.class, "2020-01-01", FAIL_MSG);
        _verifyInvalid(OVERFLOWING_MAPPER, LocalTime.class, "10:00", FAIL_MSG);
        _verifyInvalid(OVERFLOWING_MAPPER, MonthDay.class, "--01-01", FAIL_MSG);
        _verifyInvalid(OVERFLOWING_MAPPER, YearMonth.class, "2020-01", FAIL_MSG);

        // with valid zone id suffix
        _verifyInvalid(OVERFLOWING_MAPPER, DateTime.class, "2020-01-01[UTC]", FAIL_MSG);
        // not a valid zone id suffix (custom pattern may contain literal '[')
        _verifyInvalid(OVERFLOWING_MAPPER, DateTime.class, "2020-01-01[UTC", FAIL_MSG);
    }

    @Test
    public void testOverflowForKey() throws Exception
    {
        _verifyInvalidKey(OVERFLOWING_MAPPER, new TypeReference<Map<LocalDate, Integer>>() { },
                LocalDate.class, "2020-01-01", FAIL_MSG);
    }

    /*
    /**********************************************************************
    /* Helper methods
    /**********************************************************************
     */

    private void _verifyInvalidKey(TypeReference<?> mapType, Class<?> keyType,
            String key, String expMsg)
    {
        _verifyInvalidKey(MAPPER, mapType, keyType, key, expMsg);
    }

    private void _verifyInvalidKey(ObjectMapper mapper, TypeReference<?> mapType, Class<?> keyType,
            String key, String expMsg)
    {
        InvalidFormatException e = assertThrows(InvalidFormatException.class,
                () -> mapper.readValue(a2q("{'"+key+"':1}"), mapType));
        verifyException(e, "Cannot deserialize Map key of type `"+keyType.getName()+"`");
        verifyException(e, expMsg);
        assertEquals(key, e.getValue());
        assertEquals(keyType, e.getTargetType());
    }

    private void _verifyInvalid(Class<?> type, String value, String expMsg) {
        _verifyInvalid(MAPPER, type, value, expMsg);
    }

    private void _verifyInvalid(ObjectMapper mapper, Class<?> type, String value, String expMsg)
    {
        InvalidFormatException e = verifyInvalidFormat(mapper, q(value), type, value,
                "Cannot deserialize value of type `"+type.getName()+"` from String", expMsg);
        assertEquals(type, e.getTargetType());
    }
}
