package tools.jackson.datatype.joda.ser;

import java.text.SimpleDateFormat;
import java.util.Collections;

import org.joda.time.*;
import org.joda.time.format.ISODateTimeFormat;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import tools.jackson.core.json.JsonWriteFeature;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.module.SimpleModule;

import tools.jackson.datatype.joda.JodaTestBase;
import tools.jackson.datatype.joda.cfg.JacksonJodaDateFormat;

import static org.junit.jupiter.api.Assertions.*;

public class JodaSerializationTest extends JodaTestBase
{
    static class Container<T> {
        T contents;

        public Container(T contents) {
            this.contents = contents;
        }

        public T getContents() {
            return contents;
        }
    }

    static class FormattedInterval {
        @JsonFormat(timezone="EST")
        public Interval interval;
    }

    private final static ObjectMapper MAPPER = mapperWithModuleBuilder()
            .enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS,
                    DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS)
            .disable(JsonWriteFeature.ESCAPE_FORWARD_SLASHES)
            .build();

    // Dates, durations are numbers/arrays by default, but can be forced to be Strings
    private final static ObjectWriter TEXT_WRITER = MAPPER.writer()
            .without(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
            .without(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS);

    private final static ObjectMapper POLYMORPHIC_MAPPER = MAPPER.rebuild()
            .addMixIn(Duration.class, MixinForPolymorphism.class)
            .addMixIn(Interval.class, MixinForPolymorphism.class)
            .addMixIn(LocalDate.class, MixinForPolymorphism.class)
            .addMixIn(LocalDateTime.class, MixinForPolymorphism.class)
            .addMixIn(LocalTime.class, MixinForPolymorphism.class)
            .addMixIn(Period.class, MixinForPolymorphism.class)
            .build();

    private final static ObjectWriter POLYMORPHIC_TEXT_WRITER = POLYMORPHIC_MAPPER.writer()
            .without(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS);

    /*
    /**********************************************************************
    /* Tests for LocalDate, LocalTime, LocalDateTime types
    /**********************************************************************
     */

    @Test
    public void testLocalDateSer() throws Exception
    {
        LocalDate date = new LocalDate(2001, 5, 25);
        assertEquals("[2001,5,25]", MAPPER.writeValueAsString(date));
        assertEquals(q("2001-05-25"), TEXT_WRITER.writeValueAsString(date));
        assertEquals("[\"org.joda.time.LocalDate\",\"2001-05-25\"]",
                POLYMORPHIC_TEXT_WRITER.writeValueAsString(date));

        // We can also configure beans to not include empty values. In this case,
        // JodaDateSerializerBase#isEmpty is called to check if the value is empty.
        ObjectMapper mapper = MAPPER.rebuild()
                .changeDefaultPropertyInclusion(incl -> incl.withValueInclusion(JsonInclude.Include.NON_EMPTY))
                .build();
        assertEquals("{\"contents\":[2001,5,25]}", mapper.writeValueAsString(new Container<LocalDate>(date)));

        // also verify pruning by NON_EMPTY
        assertEquals("{}", mapper.writeValueAsString(new Container<LocalDate>(null)));
    }

    @Test
    public void testLocalTimeSer() throws Exception
    {
        LocalTime time = new LocalTime(13,20,54);
        assertEquals("[13,20,54,0]", MAPPER.writeValueAsString(time));
        assertEquals(q("13:20:54.000"), TEXT_WRITER.writeValueAsString(time));
        assertEquals("[\"org.joda.time.LocalTime\",\"13:20:54.000\"]",
                POLYMORPHIC_TEXT_WRITER.writeValueAsString(time));
    }

    @Test
    public void testLocalTimeSerWithFormatOverride() throws Exception
    {
        LocalTime time = new LocalTime(13,20,54);
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addModule(new SimpleModule("TestModule")
                        .addSerializer(LocalTime.class, new LocalTimeSerializer(
                                new JacksonJodaDateFormat(ISODateTimeFormat.hourMinute()), 1)))
                .build();

        assertEquals(q("13:20"), mapper.writeValueAsString(time));
        assertEquals(a2q("{'contents':'13:20'}"), mapper.writeValueAsString(new Container<>(time)));
    }

    @Test
    public void testLocalDateTimeSer() throws Exception
    {
        LocalDateTime date = new LocalDateTime(2001, 5, 25, 10, 15, 30, 37);
        assertEquals("[2001,5,25,10,15,30,37]", MAPPER.writeValueAsString(date));
        assertEquals(q("2001-05-25T10:15:30.037"), TEXT_WRITER.writeValueAsString(date));
        assertEquals("[\"org.joda.time.LocalDateTime\",\"2001-05-25T10:15:30.037\"]",
                POLYMORPHIC_TEXT_WRITER.writeValueAsString(date));
    }

    /*
    /**********************************************************************
    /* Tests for Instant type
    /**********************************************************************
     */

    @Test
    public void testInstantSer() throws Exception
    {
        Instant instant = new Instant(0L);
        assertEquals("0", MAPPER.writeValueAsString(instant));
        assertEquals(q("1970-01-01T00:00:00.000Z"), TEXT_WRITER.writeValueAsString(instant));
        // and with custom format
        assertEquals(a2q("{'value':'01/01/1970 00_00_00_000'}"),
                TEXT_WRITER.writeValueAsString(new FormattedInstant(instant)));
    }

    // [datatype-joda#60]
    @Test
    public void testInstantConversion() throws Exception
    {
        final ObjectMapper mapper = mapperWithModuleBuilder()
                .disable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS)
                .defaultDateFormat(new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'"))
                .build();
        assertEquals(q("2015-05-13T06:29:32.205Z"),
                mapper.writeValueAsString(new Instant(1431498572205L)));
    }

    /*
    /**********************************************************************
    /* Tests for Interval type
    /**********************************************************************
     */

    @Test
    public void testIntervalSer() throws Exception
    {
        Interval interval = new Interval(1396439982, 1396440001);
        assertEquals(q("1396439982-1396440001"), MAPPER.writeValueAsString(interval));
        // related to #48
        assertEquals(q("1970-01-17T03:53:59.982Z/1970-01-17T03:54:00.001Z"),
                MAPPER.writer().without(DateTimeFeature.WRITE_DURATIONS_AS_TIMESTAMPS)
                        .writeValueAsString(interval));
        assertEquals("[\"org.joda.time.Interval\",\"1396439982-1396440001\"]",
                POLYMORPHIC_MAPPER.writeValueAsString(interval));
    }

    @Test
    public void testIntervalWithTimeZoneOverride() throws Exception
    {
        FormattedInterval input = new FormattedInterval();
        input.interval = new Interval(1396439982, 1396440001);
        Interval result = MAPPER.readValue(MAPPER.writeValueAsString(input),
                FormattedInterval.class).interval;

        assertEquals(1396439982, result.getStartMillis());
        assertEquals(1396440001, result.getEndMillis());
        // Ensure timezone sticks: is this stable enough for testing?
        assertEquals("America/New_York", result.getStart().getZone().getID());
    }

    /*
    /**********************************************************************
    /* Tests for Period, Duration types
    /**********************************************************************
     */

    @Test
    public void testPeriodSer() throws Exception
    {
        Period in = new Period(1, 2, 3, 4);
        assertEquals(q("PT1H2M3.004S"), MAPPER.writeValueAsString(in));
        assertEquals("[\"org.joda.time.Period\",\"PT1H2M3.004S\"]",
                POLYMORPHIC_MAPPER.writeValueAsString(in));
    }

    @Test
    public void testDurationSer() throws Exception
    {
        Duration d = new Duration(3123422);
        assertEquals("3123422", MAPPER.writeValueAsString(d));
        assertEquals(q("PT3123.422S"), TEXT_WRITER.writeValueAsString(d));
        assertEquals("[\"org.joda.time.Duration\",3123422]",
                POLYMORPHIC_MAPPER.writeValueAsString(d));
    }

    @Test
    public void testSingleFieldPeriodSer() throws Exception
    {
        assertEquals("1", MAPPER.writeValueAsString(Hours.hours(1)));
        assertEquals("2", MAPPER.writeValueAsString(Minutes.minutes(2)));
        assertEquals("3", MAPPER.writeValueAsString(Seconds.seconds(3)));
        assertEquals("4", MAPPER.writeValueAsString(Months.months(4)));
        assertEquals("5", MAPPER.writeValueAsString(Years.years(5)));
        assertEquals("6", MAPPER.writeValueAsString(Weeks.weeks(6)));
        assertEquals("{\"days\":7}",
                MAPPER.writeValueAsString(Collections.singletonMap("days", Days.days(7))));
    }

    /*
    /**********************************************************************
    /* Tests for MonthDay, YearMonth types
    /**********************************************************************
     */

    @Test
    public void testMonthDaySer() throws Exception
    {
        MonthDay monthDay = new MonthDay(7, 23);
        assertEquals(q("--07-23"), MAPPER.writeValueAsString(monthDay));
        assertEquals(a2q("{'value':'07:23'}"),
                MAPPER.writeValueAsString(new FormattedMonthDay(monthDay)));
    }

    @Test
    public void testYearMonthSer() throws Exception
    {
        YearMonth yearMonth = new YearMonth(2013, 8);
        assertEquals(q("2013-08"), MAPPER.writeValueAsString(yearMonth));
        assertEquals(a2q("{'value':'2013/08'}"),
                MAPPER.writeValueAsString(new FormattedYearMonth(yearMonth)));
    }
}
