package tools.jackson.datatype.joda;

import java.util.Locale;
import java.util.TimeZone;

import org.joda.time.*;
import org.joda.time.format.DateTimeFormat;
import org.joda.time.format.ISODateTimeFormat;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.module.SimpleModule;

import tools.jackson.datatype.joda.cfg.FormatConfig;
import tools.jackson.datatype.joda.cfg.JacksonJodaDateFormat;
import tools.jackson.datatype.joda.deser.DateTimeDeserializer;
import tools.jackson.datatype.joda.deser.InstantDeserializer;
import tools.jackson.datatype.joda.ser.DateTimeSerializer;
import tools.jackson.datatype.joda.ser.IntervalSerializer;
import tools.jackson.datatype.joda.ser.LocalDateTimeSerializer;

import static org.junit.jupiter.api.Assertions.*;

// Tests for interaction of `@JsonFormat` pattern, time zone and locale with those of
// the default formats
public class JsonFormatTest extends JodaTestBase
{
    static class PatternDateTime {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        public DateTime value;

        protected PatternDateTime() { }
        public PatternDateTime(DateTime v) { value = v; }
    }

    static class PatternInstant {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        public Instant value;

        protected PatternInstant() { }
        public PatternInstant(Instant v) { value = v; }
    }

    static class PatternInterval {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        public Interval value;

        protected PatternInterval() { }
        public PatternInterval(Interval v) { value = v; }
    }

    static class PatternAndZoneInterval {
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "Asia/Taipei")
        public Interval value;

        public PatternAndZoneInterval(Interval v) { value = v; }
    }

    // 2020-01-01T00:00:00Z
    private final static long TIMESTAMP = 1577836800000L;

    // 2009-04-01T04:03:02.001Z == 2009-04-01T12:03:02.001 in Asia/Taipei
    private final static long TAIPEI_TIMESTAMP = 1238558582001L;

    // Two zones, so that tests fail on any host regardless of its default zone
    private final static DateTimeZone TAIPEI = DateTimeZone.forID("Asia/Taipei"); // +08:00
    private final static DateTimeZone PARIS = DateTimeZone.forID("Europe/Paris"); // +01:00 in January

    private final static String PATTERN = "yyyy-MM-dd HH:mm:ss";

    private final static ObjectWriter OWN_ZONE_WRITER = mapperWithModule().writer()
            .without(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE);

    private final String DOC = a2q("{'value':'2020-01-01 00:00:00'}");

    // Zone of the format itself, not explicitly set, is only left to apply when the
    // context zone is the same: default formats are in that position whenever the
    // mapper takes its default zone from Joda (`DateTimeZone.xxx.toTimeZone()`)
    private static ObjectMapper _mapperWithFormatZone(DateTimeZone zone)
    {
        JacksonJodaDateFormat parser = new JacksonJodaDateFormat(
                ISODateTimeFormat.dateTimeParser().withZone(zone));
        JacksonJodaDateFormat printer = new JacksonJodaDateFormat(
                ISODateTimeFormat.dateTime().withZone(zone));
        return jodaMapperBuilder(zone.toTimeZone())
                .addModule(new SimpleModule()
                        .addDeserializer(DateTime.class, _dateTimeDeserializer(parser))
                        .addDeserializer(Instant.class, new InstantDeserializer(parser))
                        .addSerializer(DateTime.class, new DateTimeSerializer(printer))
                        .addSerializer(Interval.class, new IntervalSerializer(printer)))
                .build();
    }

    @SuppressWarnings("unchecked")
    private static ValueDeserializer<DateTime> _dateTimeDeserializer(JacksonJodaDateFormat parser) {
        return (ValueDeserializer<DateTime>) (ValueDeserializer<?>)
                new DateTimeDeserializer(DateTime.class, parser);
    }

    /*
    /**********************************************************************
    /* Test methods, `pattern` and time zone [datatype-joda#220]
    /* (must not discard the time zone of the format it replaces, or values without
    /* offset are resolved -- and written -- using the JVM default time zone)
    /**********************************************************************
     */

    @Test
    public void testPatternRetainsFormatTimeZone() throws Exception
    {
        JacksonJodaDateFormat format = FormatConfig.DEFAULT_DATETIME_PARSER
                .withFormat(PATTERN);
        assertEquals(DateTimeZone.UTC, format.rawFormatter().getZone());
    }

    // Not all Joda zones can be converted to JDK time zone and back: offset with
    // seconds is one that can not
    @Test
    public void testPatternRetainsNonJdkTimeZone() throws Exception
    {
        DateTimeZone zone = DateTimeZone.forOffsetMillis(28830000);
        assertEquals("+08:00:30", zone.getID());
        JacksonJodaDateFormat format = new JacksonJodaDateFormat(
                ISODateTimeFormat.dateTime().withZone(zone))
                .withFormat(PATTERN);
        assertEquals(zone, format.rawFormatter().getZone());
    }

    // Formatter passed to constructor need not have time zone, even if base format does
    @Test
    public void testPatternRetainsBaseTimeZoneWithZonelessFormatter() throws Exception
    {
        // First: explicitly specified time zone
        _verifyZonelessFormatter(FormatConfig.DEFAULT_DATETIME_PARSER
                .withTimeZone(TAIPEI.toTimeZone()), TAIPEI);
        // and then one from formatter of the base format
        _verifyZonelessFormatter(new JacksonJodaDateFormat(
                ISODateTimeFormat.dateTimeParser().withZone(PARIS)), PARIS);
    }

    // Explicitly specified time zone has precedence over that of the formatter
    @Test
    public void testPatternRetainsExplicitTimeZoneOverFormatterZone() throws Exception
    {
        JacksonJodaDateFormat format = new JacksonJodaDateFormat(
                FormatConfig.DEFAULT_DATETIME_PARSER.withTimeZone(TAIPEI.toTimeZone()),
                DateTimeFormat.forPattern("yyyy-MM-dd").withZone(PARIS))
                .withFormat(PATTERN);
        assertTrue(format.isTimezoneExplicit());
        assertEquals(TAIPEI, format.getTimeZone());
        assertEquals(TAIPEI, format.rawFormatter().getZone());
    }

    private void _verifyZonelessFormatter(JacksonJodaDateFormat base, DateTimeZone expZone)
    {
        JacksonJodaDateFormat format = new JacksonJodaDateFormat(base,
                DateTimeFormat.forPattern("yyyy-MM-dd"));
        assertNull(format.rawFormatter().getZone());
        assertEquals(expZone,
                format.withFormat(PATTERN).rawFormatter().getZone());
    }

    @Test
    public void testDeserWithPatternUsesFormatTimeZone() throws Exception
    {
        // "2020-01-01 00:00:00" is 2019-12-31T16:00:00Z in Taipei, 2019-12-31T23:00:00Z in Paris
        _verifyDeser(TAIPEI, 1577808000000L);
        _verifyDeser(PARIS, 1577833200000L);
    }

    @Test
    public void testSerWithPatternUsesFormatTimeZone() throws Exception
    {
        _verifySer(TAIPEI, "2020-01-01 08:00:00", "2020-01-01 08:00:01");
        _verifySer(PARIS, "2020-01-01 01:00:00", "2020-01-01 01:00:01");
    }

    // Without `WRITE_DATES_WITH_CONTEXT_TIME_ZONE`, `Interval` is written using its own
    // zone, whether context zone is same as that of the default format (UTC) or not
    @Test
    public void testIntervalWithPatternUsesOwnTimeZone() throws Exception
    {
        Interval interval = new Interval(TIMESTAMP, TIMESTAMP + 1000L, PARIS);
        for (DateTimeZone contextZone : new DateTimeZone[] { DateTimeZone.UTC, TAIPEI }) {
            assertEquals(a2q("{'value':'2020-01-01 01:00:00/2020-01-01 01:00:01'}"),
                    OWN_ZONE_WRITER.with(contextZone.toTimeZone())
                            .writeValueAsString(new PatternInterval(interval)),
                    "Context zone "+contextZone);
        }
    }

    // But explicit `@JsonFormat(timezone)` has precedence over zone of the value
    @Test
    public void testIntervalWithPatternAndExplicitTimeZone() throws Exception
    {
        assertEquals(a2q("{'value':'2020-01-01 08:00:00/2020-01-01 08:00:01'}"),
                OWN_ZONE_WRITER.writeValueAsString(new PatternAndZoneInterval(
                        new Interval(TIMESTAMP, TIMESTAMP + 1000L, PARIS))));
    }

    private void _verifyDeser(DateTimeZone zone, long expMillis) throws Exception
    {
        ObjectMapper mapper = _mapperWithFormatZone(zone);
        assertEquals(expMillis,
                mapper.readValue(DOC, PatternDateTime.class).value.getMillis(),
                "DateTime for "+zone);
        assertEquals(expMillis,
                mapper.readValue(DOC, PatternInstant.class).value.getMillis(),
                "Instant for "+zone);
    }

    // Values in a different zone (UTC) must still be written using the format zone
    private void _verifySer(DateTimeZone zone, String expText, String expEndText)
        throws Exception
    {
        ObjectMapper mapper = _mapperWithFormatZone(zone);
        assertEquals(a2q("{'value':'"+expText+"'}"),
                mapper.writeValueAsString(new PatternDateTime(
                        new DateTime(TIMESTAMP, DateTimeZone.UTC))),
                "DateTime for "+zone);
        assertEquals(a2q("{'value':'"+expText+"/"+expEndText+"'}"),
                mapper.writeValueAsString(new PatternInterval(
                        new Interval(TIMESTAMP, TIMESTAMP + 1000L, DateTimeZone.UTC))),
                "Interval for "+zone);
    }

    /*
    /**********************************************************************
    /* Test methods, time zone same as default [datatype-joda#194]
    /* (must be considered explicit even if same as the non-explicit zone of the
    /* default format; numeric deserialization tested elsewhere)
    /*
    /* Default formats use JVM default zone: mimic that with a non-explicit Taipei
    /* zone to avoid dependency on JVM zone
    /**********************************************************************
     */

    // String without offset must be parsed using configured zone, not context zone (UTC)
    @Test
    public void testDateTimeDeserFromStringWithFormatTimeZoneSameAsDefault() throws Exception
    {
        JacksonJodaDateFormat fmt = new JacksonJodaDateFormat(
                ISODateTimeFormat.dateTimeParser().withZone(TAIPEI));
        ObjectMapper mapper = jodaMapperBuilder(TimeZone.getTimeZone("UTC"))
                .addModule(new SimpleModule()
                        .addDeserializer(DateTime.class, _dateTimeDeserializer(fmt)))
                .withConfigOverride(DateTime.class,
                        o -> o.setFormat(JsonFormat.Value.empty().withTimeZone(TAIPEI.toTimeZone())))
                .build();
        DateTime result = mapper.readValue(q("2009-04-01T12:03:02.001"), DateTime.class);
        assertEquals(TAIPEI_TIMESTAMP, result.getMillis());
    }

    @Test
    public void testLocalDateTimeSerAsTimestampWithFormatTimeZoneSameAsDefault() throws Exception
    {
        JacksonJodaDateFormat fmt = new JacksonJodaDateFormat(
                ISODateTimeFormat.dateTime().withZone(TAIPEI));
        ObjectMapper mapper = jodaMapperBuilder(TimeZone.getTimeZone("UTC"))
                .addModule(new SimpleModule()
                        .addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(fmt)))
                .withConfigOverride(LocalDateTime.class,
                        o -> o.setFormat(JsonFormat.Value.forShape(JsonFormat.Shape.NUMBER)
                                .withTimeZone(TAIPEI.toTimeZone())))
                .build();
        assertEquals(String.valueOf(TAIPEI_TIMESTAMP),
                mapper.writeValueAsString(new LocalDateTime(2009, 4, 1, 12, 3, 2, 1)));
    }

    /*
    /**********************************************************************
    /* Test methods, locale same as default [datatype-joda#223]
    /* (must be considered explicit, and win over the context locale)
    /**********************************************************************
     */

    private final static String LOCALE_PATTERN = "dd MMMM yyyy";

    private final static LocalDate LOCAL_DATE = new LocalDate(2020, 1, 1);

    // Locale a format has when none was specified: the JVM default one
    private final static Locale DEFAULT_LOCALE = FormatConfig.DEFAULT_LOCAL_DATEONLY_FORMAT
            .getLocale();

    // Context locale: one that prints the month name differently from the default one
    private final static Locale OTHER_LOCALE =
            _print(Locale.GERMANY).equals(_print(DEFAULT_LOCALE)) ? Locale.FRANCE : Locale.GERMANY;

    private final static ObjectMapper LOCALE_MAPPER = mapperWithModuleBuilder()
            .defaultLocale(OTHER_LOCALE)
            .withConfigOverride(LocalDate.class,
                    o -> o.setFormat(JsonFormat.Value.empty()
                            .withPattern(LOCALE_PATTERN)
                            .withLocale(DEFAULT_LOCALE)))
            .build();

    @Test
    public void testSerWithFormatLocaleSameAsDefault() throws Exception
    {
        assertEquals(q(_print(DEFAULT_LOCALE)),
                LOCALE_MAPPER.writeValueAsString(LOCAL_DATE));
    }

    @Test
    public void testDeserWithFormatLocaleSameAsDefault() throws Exception
    {
        assertEquals(LOCAL_DATE,
                LOCALE_MAPPER.readValue(q(_print(DEFAULT_LOCALE)), LocalDate.class));
    }

    private static String _print(Locale locale) {
        return DateTimeFormat.forPattern(LOCALE_PATTERN).withLocale(locale).print(LOCAL_DATE);
    }
}
