package tools.jackson.datatype.joda.cfg;

import java.io.IOException;
import java.util.Locale;

import org.joda.time.Duration;
import org.joda.time.Period;
import org.joda.time.format.PeriodFormatter;

import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;

/**
 * Simple container used to encapsulate (some of) gory details of
 * customizations related to date/time formatting.
 */
public class JacksonJodaPeriodFormat extends JacksonJodaFormatBase
{
    protected final PeriodFormatter _formatter;

    // Constructor called by FormatConfig for baseline defaults
    public JacksonJodaPeriodFormat(PeriodFormatter defaultFormatter) {
        super();
        _formatter = defaultFormatter;
    }

    public JacksonJodaPeriodFormat(JacksonJodaPeriodFormat base, Locale locale)
    {
        super(base, locale);
        PeriodFormatter f = base._formatter;
        if (locale != null) {
            f = f.withLocale(locale);
        }
        _formatter = f;
    }

    public JacksonJodaPeriodFormat(JacksonJodaPeriodFormat base, Boolean useTimestamp)
    {
        super(base, useTimestamp);
        _formatter = base._formatter;
    }

    /**
     * @since 2.9
     */
    public PeriodFormatter nativeFormatter() {
        return _formatter;
    }

    /*
    /**********************************************************
    /* Factory methods
    /**********************************************************
     */

    // 30-Jun-2015, tatu: not 100% it's needed, but support for now...
    public JacksonJodaPeriodFormat withUseTimestamp(Boolean useTimestamp) {
        if (_useTimestamp != null && _useTimestamp.equals(useTimestamp)) {
            return this;
        }
        return new JacksonJodaPeriodFormat(this, useTimestamp);
    }
    
    public JacksonJodaPeriodFormat withFormat(String format) {
        /* 17-Nov-2014, tatu: Does not look like there is all that much
         *   that can be customized... At most we might be able to
         *   use "alternate" variant?
         */
        return this;
    }

    public JacksonJodaPeriodFormat withLocale(Locale locale) {
        // [datatype-joda#223]: only short-circuit if already explicit: locale that is
        // same as (non-explicit) JVM default must still become explicit
        if ((locale == null) || (_explicitLocale && locale.equals(_locale))) {
            return this;
        }
        return new JacksonJodaPeriodFormat(this, locale);
    }

    /*
    /**********************************************************
    /* Factory methods for other types
    /**********************************************************
     */

    public PeriodFormatter createFormatter(SerializationContext ctxt)
    {
        PeriodFormatter formatter = _formatter;
        
        if (!_explicitLocale) {
            Locale loc = ctxt.getLocale();
            if (loc != null && !loc.equals(_locale)) {
                formatter = formatter.withLocale(loc);
            }
        }
        return formatter;
    }


    /**
     * @since 2.9
     */
    public Period parsePeriod(DeserializationContext ctxt, String str) throws IOException
    {
        return _formatter.parsePeriod(str);
    }

    /**
     * Method for parsing given String as a {@link Duration}: in addition to the
     * period notation {@link #parsePeriod} accepts, this also accepts the plain
     * second count {@link Duration#toString()} writes, whose value may exceed the
     * {@code int} range (and the digit count) the ISO period parser is limited to.
     * The latter notation is accepted regardless of configured formatter.
     *
     * @since 3.4
     */
    public Duration parseDuration(DeserializationContext ctxt, String str) throws IOException
    {
        // Choose by notation, instead of retrying on failure, to avoid cost of exceptions
        if (_isSecondCount(str)) {
            return new Duration(str);
        }
        return parsePeriod(ctxt, str).toStandardDuration();
    }

    // Whether value is of form `PT[-]<digits>[.[<digits>]]S`: superset of what
    // `Duration.toString()` writes, all of which `new Duration(String)` accepts
    private static boolean _isSecondCount(String str)
    {
        final int end = str.length() - 1;
        if (end < 3 || str.charAt(0) != 'P' || str.charAt(1) != 'T' || str.charAt(end) != 'S') {
            return false;
        }
        final int first = (str.charAt(2) == '-') ? 3 : 2;
        boolean dot = false;
        for (int i = first; i < end; ++i) {
            final char c = str.charAt(i);
            if (c == '.' && !dot && i > first) {
                dot = true;
            } else if (c < '0' || c > '9') {
                return false;
            }
        }
        return end > first;
    }
}
