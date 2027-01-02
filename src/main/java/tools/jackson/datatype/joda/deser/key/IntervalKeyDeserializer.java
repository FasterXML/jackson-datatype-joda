package tools.jackson.datatype.joda.deser.key;

import java.util.TimeZone;

import org.joda.time.DateTimeZone;
import org.joda.time.Interval;

import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.datatype.joda.deser.IntervalDeserializer;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationContext;

/**
 * Reads {@link Interval} Map keys, in the ISO-8601 forms that
 * {@link IntervalDeserializer} accepts for values.
 *
 * @since 3.4
 */
public class IntervalKeyDeserializer extends JodaKeyDeserializer
{
    // For access to parsing of values
    private static final class Parser extends IntervalDeserializer {
        Interval parse(DeserializationContext ctxt, String value, int separator) {
            return _fromISOString(ctxt, value, separator);
        }
    }

    private static final Parser PARSER = new Parser();

    @Override
    protected Object deserialize(String key, DeserializationContext ctxt)
        throws JacksonException
    {
        final int separator = key.indexOf('/');
        if (separator < 1) {
            return ctxt.handleWeirdKey(Interval.class, key,
                    "no slash found to separate start, end");
        }
        final Interval result = _parseKey(ctxt, Interval.class, key,
                k -> PARSER.parse(ctxt, k, separator));
        if (result != null && ctxt.isEnabled(DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)) {
            final TimeZone tz = ctxt.getTimeZone();
            if (tz != null) {
                return result.withChronology(result.getChronology()
                        .withZone(DateTimeZone.forTimeZone(tz)));
            }
        }
        return result;
    }
}
