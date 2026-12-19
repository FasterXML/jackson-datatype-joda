package tools.jackson.datatype.joda;

import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.joda.time.Instant;
import org.joda.time.Interval;
import org.joda.time.format.DateTimeFormat;
import org.joda.time.format.ISODateTimeFormat;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.datatype.joda.cfg.FormatConfig;
import tools.jackson.datatype.joda.cfg.JacksonJodaDateFormat;
import tools.jackson.datatype.joda.deser.DateTimeDeserializer;
import tools.jackson.datatype.joda.deser.InstantDeserializer;
import tools.jackson.datatype.joda.ser.DateTimeSerializer;
import tools.jackson.datatype.joda.ser.IntervalSerializer;

import static org.junit.jupiter.api.Assertions.*;

// [datatype-joda#220]: `@JsonFormat(pattern)` must not discard the time zone of the
// format it replaces, or date/time values without offset are resolved (and written)
// using the JVM default time zone instead of the configured one
public class JsonFormatPatternTimeZoneTest extends JodaTestBase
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

    // Two zones, so that tests fail on any host regardless of its default zone
    private final static DateTimeZone TAIPEI = DateTimeZone.forID("Asia/Taipei"); // +08:00
    private final static DateTimeZone PARIS = DateTimeZone.forID("Europe/Paris"); // +01:00 in January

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
        @SuppressWarnings("unchecked")
        ValueDeserializer<DateTime> dateTimeDeser = (ValueDeserializer<DateTime>) (ValueDeserializer<?>)
                new DateTimeDeserializer(DateTime.class, parser);
        return jodaMapperBuilder(zone.toTimeZone())
                .addModule(new SimpleModule()
                        .addDeserializer(DateTime.class, dateTimeDeser)
                        .addDeserializer(Instant.class, new InstantDeserializer(parser))
                        .addSerializer(DateTime.class, new DateTimeSerializer(printer))
                        .addSerializer(Interval.class, new IntervalSerializer(printer)))
                .build();
    }

    @Test
    public void testPatternRetainsFormatTimeZone() throws Exception
    {
        JacksonJodaDateFormat format = FormatConfig.DEFAULT_DATETIME_PARSER
                .withFormat("yyyy-MM-dd HH:mm:ss");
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
                .withFormat("yyyy-MM-dd HH:mm:ss");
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
                .withFormat("yyyy-MM-dd HH:mm:ss");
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
                format.withFormat("yyyy-MM-dd HH:mm:ss").rawFormatter().getZone());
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
            ObjectMapper mapper = jodaMapperBuilder(contextZone.toTimeZone())
                    .disable(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE)
                    .build();
            assertEquals(a2q("{'value':'2020-01-01 01:00:00/2020-01-01 01:00:01'}"),
                    mapper.writeValueAsString(new PatternInterval(interval)),
                    "Context zone "+contextZone);
        }
    }

    // But explicit `@JsonFormat(timezone)` has precedence over zone of the value
    @Test
    public void testIntervalWithPatternAndExplicitTimeZone() throws Exception
    {
        ObjectMapper mapper = jodaMapperBuilder(DateTimeZone.UTC.toTimeZone())
                .disable(DateTimeFeature.WRITE_DATES_WITH_CONTEXT_TIME_ZONE)
                .build();
        assertEquals(a2q("{'value':'2020-01-01 08:00:00/2020-01-01 08:00:01'}"),
                mapper.writeValueAsString(new PatternAndZoneInterval(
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
}
