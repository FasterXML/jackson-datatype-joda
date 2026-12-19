package tools.jackson.datatype.joda.deser;

import org.joda.time.MonthDay;
import org.joda.time.YearMonth;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

// NOTE: `MonthDay`, `YearMonth` equality includes Chronology (UTC one for expected values)
public class MonthDayYearMonthDeserTest extends JodaTestBase
{
    private final static ObjectMapper MAPPER = mapperWithModule();

    /*
    /**********************************************************************
    /* Test methods, MonthDay
    /**********************************************************************
     */

    @Test
    public void testDeserMonthDay() throws Exception
    {
        final MonthDay exp = new MonthDay(7, 23);
        assertEquals(exp, MAPPER.readValue(q(exp.toString()), MonthDay.class));
        // time zone should have no effect
        assertEquals(exp, mapperWithModule("Europe/Paris").readValue(q(exp.toString()), MonthDay.class));

        assertNull(MAPPER.readValue(q(""), MonthDay.class));
    }

    @Test
    public void testDeserMonthDayFailsForUnexpectedType() throws Exception
    {
        verifyReadFails(MismatchedInputException.class, MAPPER, "{\"month\":8}", MonthDay.class,
                "Cannot deserialize value of type", "from Object value (token");
    }

    @Test
    public void testDeserMonthDayCustomFormat() throws Exception
    {
        assertEquals(new MonthDay(12, 20),
                MAPPER.readValue(a2q("{'value':'12:20'}"), FormattedMonthDay.class).value);

        // or with config override
        ObjectMapper mapper = mapperWithModuleBuilder()
                .withConfigOverride(MonthDay.class,
                        co -> co.setFormat(JsonFormat.Value.forPattern("MM|dd")))
                .build();
        final MonthDay input = new MonthDay(12, 20);
        assertEquals(q("12|20"), mapper.writeValueAsString(input));
        assertEquals(input, mapper.readValue(q("12|20"), MonthDay.class));
    }

    /*
    /**********************************************************************
    /* Test methods, YearMonth
    /**********************************************************************
     */

    @Test
    public void testDeserYearMonth() throws Exception
    {
        final YearMonth exp = new YearMonth(2013, 8);
        assertEquals(exp, MAPPER.readValue(q(exp.toString()), YearMonth.class));
        // time zone should have no effect
        assertEquals(exp, mapperWithModule("America/Los_Angeles")
                .readValue(q(exp.toString()), YearMonth.class));

        verifyReadFromEmptyString(YearMonth.class);
    }

    @Test
    public void testDeserYearMonthFailsForOutOfRangeYear() throws Exception
    {
        for (String value : new String[] { "292278994-01", "-292275055-12",
                "600000000-01", "999999999-06", "-999999999-06" }) {
            verifyInvalidFormat(MAPPER, q(value), YearMonth.class, value);
        }
        assertEquals(new YearMonth(292278993, 12), MAPPER.readValue(q("292278993-12"), YearMonth.class));
    }

    @Test
    public void testDeserYearMonthFailsForUnexpectedType() throws Exception
    {
        verifyReadFails(MismatchedInputException.class, MAPPER, "{\"year\":2013}", YearMonth.class,
                "Cannot deserialize value of type ", "from Object value");
    }

    @Test
    public void testDeserYearMonthCustomFormat() throws Exception
    {
        assertEquals(new YearMonth(2013, 8),
                MAPPER.readValue(a2q("{'value':'2013/8'}"), FormattedYearMonth.class).value);
    }
}
