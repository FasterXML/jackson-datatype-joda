package tools.jackson.datatype.joda.deser;

import java.util.Map;

import org.joda.time.*;

import org.junit.jupiter.api.Test;

import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.InputCoercionException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

public class PeriodDeserializationTest extends JodaTestBase
{
    private final static ObjectMapper MAPPER = mapperWithModule();

    /*
    /**********************************************************************
    /* Tests for Period, from scalars; and as key
    /**********************************************************************
     */

    @Test
    public void testPeriodDeser() throws Exception
    {
        assertEquals(new Period(1, 2, 3, 4), MAPPER.readValue(q("PT1H2M3.004S"), Period.class));
        // also, should work as number (of milliseconds)
        assertEquals(new Period(1, 2, 3, 4), MAPPER.readValue("3723004", Period.class));
    }

    @Test
    public void testPeriodDeserWithTypeInfo() throws Exception
    {
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addMixIn(Period.class, MixinForPolymorphism.class)
                .build();
        assertEquals(new Period(1, 2, 3, 4),
                mapper.readValue("[\"org.joda.time.Period\",\"PT1H2M3.004S\"]", Period.class));
        assertEquals(new Period(1, 2, 3, 4),
                mapper.readValue("[\"org.joda.time.Period\",3723004]", Period.class));
    }

    @Test
    public void testPeriodKeyDeserialize() throws Exception
    {
        final Map<Period,Long> map = MAPPER.readValue(a2q("{'PT1H2M3.004S':0}"),
                new TypeReference<Map<Period, Long>>() { });
        assertTrue(map.containsKey(new Period(1, 2, 3, 4)));
    }

    @Test
    public void testDeserializeOutOfRangeKeyFails() throws Exception
    {
        InvalidFormatException e = assertThrows(InvalidFormatException.class,
                () -> MAPPER.readValue("{\"P4294967297D\":1}",
                        new TypeReference<Map<Period, Integer>>() { }));
        verifyException(e, "Cannot deserialize Map key of type `org.joda.time.Period`");
        verifyException(e, "Invalid Period value");
    }

    @Test
    public void testDeserializeOutOfRangeScalarFails() throws Exception
    {
        // millis that do not fit `int` seconds etc; ISO-8601 Strings with out-of-range component
        for (String json : new String[] { String.valueOf(Long.MAX_VALUE),
                q("P4294967297D"), q("P10000000000D") }) {
            verifyReadFails(InvalidFormatException.class, MAPPER, json, Period.class,
                    "Invalid Period value");
        }
    }

    /*
    /**********************************************************************
    /* Tests for ReadablePeriod, from Objects
    /**********************************************************************
     */

    @Test
    public void testDeserializeReadablePeriod() throws Exception
    {
        _verifyReadablePeriod(Seconds.seconds(12), "seconds", "12");
        _verifyReadablePeriod(Minutes.minutes(1), "minutes", "1");
        _verifyReadablePeriod(Hours.hours(2), "hours", "2");
        _verifyReadablePeriod(Days.days(2), "days", "2");
        _verifyReadablePeriod(Weeks.weeks(2), "weeks", "2");
        _verifyReadablePeriod(Months.months(2), "months", "2");
        _verifyReadablePeriod(Years.years(2), "years", "2");
    }

    @Test
    public void testDeserializeIntBoundaries() throws Exception
    {
        _verifyReadablePeriod(Days.days(Integer.MAX_VALUE), "days", "2147483647");
        _verifyReadablePeriod(Days.days(Integer.MIN_VALUE), "days", "-2147483648");
        assertEquals(Days.days(Integer.MAX_VALUE).toPeriod(),
                MAPPER.readValue(_periodJson("days", "2147483647"), Period.class));
        // String-valued numbers still accepted (as with other formats, like XML)
        _verifyReadablePeriod(Days.days(7), "days", "\"7\"");
    }

    @Test
    public void testDeserializeOutOfRangeValueFails() throws Exception
    {
        // 4294967297 used to wrap silently to 1, 2147483648 to Integer.MIN_VALUE
        for (String value : new String[] { "4294967297", "2147483648", "-2147483649",
                "18446744073709551623", "1e10",
                "\"4294967297\"", "\"1e10\"" }) {
            for (Class<?> type : new Class<?>[] { ReadablePeriod.class, Period.class }) {
                // same failure as for regular `int` properties
                JacksonException e = verifyReadFails(JacksonException.class, MAPPER,
                        _periodJson("days", value), type, "int");
                assertTrue((e instanceof InputCoercionException) || (e instanceof MismatchedInputException),
                        "Unexpected exception type: "+e.getClass().getName());
            }
        }
    }

    @Test
    public void testDeserializeInvalidValueFails() throws Exception
    {
        // fractional (with `ACCEPT_FLOAT_AS_INT` disabled) or non-numeric values
        final ObjectMapper mapper = mapperWithModuleBuilder()
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .build();
        for (String value : new String[] { "1.5", "true", "[5]", "{\"x\":1}", "\"abc\"" }) {
            verifyReadFails(MismatchedInputException.class, mapper,
                    _periodJson("days", value), ReadablePeriod.class, "int");
        }
    }

    @Test
    public void testDeserializeMissingPropertiesFails() throws Exception
    {
        verifyReadFails(MismatchedInputException.class, MAPPER,
                a2q("{'fieldType':{'name':'days'},'periodType':{'name':'Days'}}"),
                ReadablePeriod.class, "Missing value property 'days'");
        for (String json : new String[] {
                "{'days':5,'periodType':{'name':'Days'}}",
                "{'fieldType':{'name':''},'days':5,'periodType':{'name':'Days'}}" }) {
            verifyReadFails(MismatchedInputException.class, MAPPER, a2q(json),
                    ReadablePeriod.class, "Missing or empty 'fieldType.name'");
        }
    }

    private void _verifyReadablePeriod(ReadablePeriod exp, String field, String value) throws Exception {
        assertEquals(exp, MAPPER.readValue(_periodJson(field, value), ReadablePeriod.class));
    }

    private String _periodJson(String field, String value) {
        // Period type has same name as field, but capitalized
        final String type = Character.toUpperCase(field.charAt(0)) + field.substring(1);
        return a2q("{'fieldType':{'name':'"+field+"'},'"+field+"':"+value
                +",'periodType':{'name':'"+type+"'}}");
    }
}
