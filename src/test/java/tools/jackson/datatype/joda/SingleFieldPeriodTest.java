package tools.jackson.datatype.joda;

import org.junit.jupiter.api.Test;

import org.joda.time.*;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.MismatchedInputException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class SingleFieldPeriodTest extends JodaTestBase
{
    private final ObjectMapper MAPPER = mapperWithModule();

    @Test
    public void roundTrip() throws Exception
    {
        for (Object value : new Object[] { Days.days(3), Hours.hours(-4), Minutes.minutes(5),
                Months.months(6), Seconds.seconds(7), Weeks.weeks(8), Years.years(9) }) {
            String json = MAPPER.writeValueAsString(value);
            assertEquals(value, MAPPER.readValue(json, value.getClass()));
        }
    }

    @Test
    public void coercionsAsForIntegers() throws Exception
    {
        assertEquals(Days.days(3), MAPPER.readValue("\"3\"", Days.class));
        assertNull(MAPPER.readValue("null", Days.class));
    }

    @Test
    public void invalidValues() throws Exception
    {
        assertThrows(MismatchedInputException.class,
                () -> MAPPER.readValue("true", Days.class));
        assertThrows(MismatchedInputException.class,
                () -> MAPPER.readValue("\"three\"", Days.class));
        // outside of `int` range
        assertThrows(tools.jackson.core.exc.InputCoercionException.class,
                () -> MAPPER.readValue("3000000000", Days.class));
    }
}
