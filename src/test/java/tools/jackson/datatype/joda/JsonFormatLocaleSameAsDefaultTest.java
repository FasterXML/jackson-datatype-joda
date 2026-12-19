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

    // Context locale: one that prints the month name differently from the default one
    private final static Locale OTHER_LOCALE =
            _print(Locale.GERMANY).equals(_print(DEFAULT_LOCALE)) ? Locale.FRANCE : Locale.GERMANY;

    @Test
    public void testSerWithFormatLocaleSameAsDefault() throws Exception
    {
        assertEquals(q(_print(DEFAULT_LOCALE)),
                _mapper().writeValueAsString(DATE));
    }

    @Test
    public void testDeserWithFormatLocaleSameAsDefault() throws Exception
    {
        assertEquals(DATE,
                _mapper().readValue(q(_print(DEFAULT_LOCALE)), LocalDate.class));
    }

    private ObjectMapper _mapper() {
        return mapperWithModuleBuilder()
                .defaultLocale(OTHER_LOCALE)
                .withConfigOverride(LocalDate.class,
                        o -> o.setFormat(JsonFormat.Value.empty()
                                .withPattern(PATTERN)
                                .withLocale(DEFAULT_LOCALE)))
                .build();
    }

    private static String _print(Locale locale) {
        return DateTimeFormat.forPattern(PATTERN).withLocale(locale).print(DATE);
    }
}
