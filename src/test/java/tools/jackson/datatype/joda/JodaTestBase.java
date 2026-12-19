package tools.jackson.datatype.joda;

import java.util.Arrays;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;

import org.joda.time.Instant;
import org.joda.time.YearMonth;
import org.joda.time.MonthDay;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.StreamReadCapability;
import tools.jackson.core.util.JacksonFeatureSet;
import tools.jackson.core.util.JsonParserDelegate;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

public abstract class JodaTestBase
{
    protected static class FormattedInstant {
        @JsonFormat(pattern = "dd/MM/yyyy HH_mm_ss_SSS")
        public Instant value;

        public FormattedInstant(Instant v) { value = v; }
        protected FormattedInstant() { }
    }

    protected static class FormattedYearMonth {
        @JsonFormat(pattern = "yyyy/MM")
        public YearMonth value;

        public FormattedYearMonth(YearMonth v) { value = v; }
        protected FormattedYearMonth() { }
    }

    protected static class FormattedMonthDay {
        @JsonFormat(pattern = "MM:dd")
        public MonthDay value;

        public FormattedMonthDay(MonthDay v) { value = v; }
        protected FormattedMonthDay() { }
    }

    // Mix-in class for forcing polymorphic handling
    @JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.WRAPPER_ARRAY)
    protected static interface MixinForPolymorphism {
    }

    // Simulates a textual format (like XML, CSV) where scalars are untyped
    protected static class UntypedScalarsParser extends JsonParserDelegate {
        public UntypedScalarsParser(JsonParser p) { super(p); }

        @Override
        public JacksonFeatureSet<StreamReadCapability> streamReadCapabilities() {
            return super.streamReadCapabilities().with(StreamReadCapability.UNTYPED_SCALARS);
        }
    }

    /*
    /**********************************************************************
    /* Shared mappers: immutable, so reused across tests
    /**********************************************************************
     */

    private final static JsonMapper SHARED_MAPPER = mapperWithModuleBuilder().build();

    private final static JsonMapper FAIL_FROM_EMPTY_STRING_MAPPER = mapperWithModuleBuilder()
            .withCoercionConfigDefaults(cfg ->
                cfg.setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail))
            .build();

    // Both keyed by time zone id
    private final static Map<String, JsonMapper> MAPPERS = new ConcurrentHashMap<>();
    private final static Map<String, JsonMapper> NO_ADJUST_MAPPERS = new ConcurrentHashMap<>();

    /*
    /**********************************************************************
    /* Factory methods
    /**********************************************************************
     */

    protected static JsonMapper.Builder mapperWithModuleBuilder() {
        return JsonMapper.builder()
                .addModule(new JodaModule());
    }

    protected static JsonMapper.Builder jodaMapperBuilder(TimeZone tz) {
        return mapperWithModuleBuilder()
                .defaultTimeZone(tz);
    }

    // NOTE: shared instance, as are ones from the other "mapperWith[out]Xxx()" methods
    protected static JsonMapper mapperWithModule() {
        return SHARED_MAPPER;
    }

    protected static JsonMapper mapperWithModule(TimeZone tz) {
        return MAPPERS.computeIfAbsent(tz.getID(), id -> jodaMapperBuilder(tz).build());
    }

    protected static JsonMapper mapperWithModule(String zoneId) {
        return mapperWithModule(TimeZone.getTimeZone(zoneId));
    }

    protected static JsonMapper mapperWithoutAdjust(TimeZone tz) {
        return NO_ADJUST_MAPPERS.computeIfAbsent(tz.getID(), id -> jodaMapperBuilder(tz)
                .disable(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
                .build());
    }

    protected static JsonMapper mapperWithoutAdjust(String zoneId) {
        return mapperWithoutAdjust(TimeZone.getTimeZone(zoneId));
    }

    protected static JsonMapper mapperWithFailFromEmptyString() {
        return FAIL_FROM_EMPTY_STRING_MAPPER;
    }

    /*
    /**********************************************************************
    /* Additional assert methods
    /**********************************************************************
     */

    // Verifies that read fails with given type of exception, with message that has
    // ALL of given substrings
    protected <X extends JacksonException> X verifyReadFails(Class<X> excType,
            ObjectMapper mapper, String json, Class<?> valueType, String... expMsgs)
    {
        X e = assertThrows(excType, () -> mapper.readValue(json, valueType),
                () -> "For "+valueType.getName()+" from: "+json);
        for (String msg : expMsgs) {
            verifyException(e, msg);
        }
        return e;
    }

    protected InvalidFormatException verifyInvalidFormat(ObjectMapper mapper, String json,
            Class<?> valueType, Object expValue, String... expMsgs)
    {
        InvalidFormatException e = verifyReadFails(InvalidFormatException.class,
                mapper, json, valueType, expMsgs);
        assertEquals(expValue, e.getValue());
        return e;
    }

    // By default empty and blank Strings are read as `null`; but may be configured to fail
    protected void verifyReadFromEmptyString(Class<?> valueType)
    {
        assertNull(SHARED_MAPPER.readValue(q(""), valueType));
        assertNull(SHARED_MAPPER.readValue(q("    "), valueType));
        verifyReadFails(InvalidFormatException.class, FAIL_FROM_EMPTY_STRING_MAPPER,
                q(""), valueType, "Cannot coerce empty String", valueType.getName());
    }

    /*
    /**********************************************************************
    /* Helper methods
    /**********************************************************************
     */

    protected void verifyException(Throwable e, String... matches)
    {
        String msg = e.getMessage();
        String lmsg = (msg == null) ? "" : msg.toLowerCase();
        for (String match : matches) {
            String lmatch = match.toLowerCase();
            if (lmsg.indexOf(lmatch) >= 0) {
                return;
            }
        }
        fail("Expected an exception with one of substrings ("+Arrays.asList(matches)+"): got one with message \""+msg+"\"");
    }

    public String q(String str) {
        return '"'+str+'"';
    }

    // @Deprecated
    public String quote(String str) {
        return q(str);
    }

    protected String a2q(String json) {
        return json.replace("'", "\"");
    }

    // @Deprecated
    protected String aposToQuotes(String json) {
        return a2q(json);
    }
}
