package tools.jackson.datatype.joda;

import java.util.Locale;

import org.joda.time.LocalDate;
import org.joda.time.format.DateTimeFormat;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonFormat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.datatype.joda.cfg.FormatConfig;

import static org.junit.jupiter.api.Assertions.*;

// `@JsonFormat(locale)` must be considered explicit even if it is the same as the
// (non-explicit) locale of the default format, so that it wins over the context
// locale; same problem as [datatype-joda#194] had for `@JsonFormat(timezone)`
public class JsonFormatLocaleSameAsDefaultTest extends JodaTestBase
{
    private final static String PATTERN = "dd MMMM yyyy";

    private final static LocalDate DATE = new LocalDate(2020, 1, 1);

    // Locale a format has when none was specified: the JVM default one
    private final static Locale DEFAULT_LOCALE = FormatConfig.DEFAULT_LOCAL_DATEONLY_FORMAT
            .getLocale();

    @Test
    public void testSerWithFormatLocaleSameAsDefault() throws Exception
    {
        assertEquals(q(_print(DEFAULT_LOCALE)),
                _mapper(_otherLocale()).writeValueAsString(DATE));
    }

    @Test
    public void testDeserWithFormatLocaleSameAsDefault() throws Exception
    {
        assertEquals(DATE,
                _mapper(_otherLocale()).readValue(q(_print(DEFAULT_LOCALE)), LocalDate.class));
    }

    private ObjectMapper _mapper(Locale contextLocale) {
        return mapperWithModuleBuilder()
                .defaultLocale(contextLocale)
                .withConfigOverride(LocalDate.class,
                        o -> o.setFormat(JsonFormat.Value.empty()
                                .withPattern(PATTERN)
                                .withLocale(DEFAULT_LOCALE)))
                .build();
    }

    private static String _print(Locale locale) {
        return DateTimeFormat.forPattern(PATTERN).withLocale(locale).print(DATE);
    }

    // JVM default locale is not known here, so the context locale to use is the
    // first candidate that prints the month name differently from it
    private static Locale _otherLocale() {
        for (Locale loc : new Locale[] {
                Locale.GERMANY, Locale.FRANCE, Locale.JAPAN, Locale.US }) {
            if (!_print(loc).equals(_print(DEFAULT_LOCALE))) {
                return loc;
            }
        }
        throw new IllegalStateException("No candidate locale differs from "+DEFAULT_LOCALE);
    }
}
