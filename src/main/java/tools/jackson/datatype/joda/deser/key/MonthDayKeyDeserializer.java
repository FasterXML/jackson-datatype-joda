package tools.jackson.datatype.joda.deser.key;

import org.joda.time.MonthDay;
import org.joda.time.format.DateTimeFormatter;

import tools.jackson.datatype.joda.cfg.FormatConfig;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationContext;

/**
 * Reads {@link MonthDay} Map keys.
 *
 * @since 3.4
 */
public class MonthDayKeyDeserializer extends JodaKeyDeserializer
{
    @Override
    protected Object deserialize(String key, DeserializationContext ctxt)
        throws JacksonException
    {
        final DateTimeFormatter parser = FormatConfig.DEFAULT_MONTH_DAY_FORMAT.createParser(ctxt);
        return _parseKey(ctxt, MonthDay.class, key, k -> {
            final MonthDay value = MonthDay.parse(k, parser);
            return value;
        });
    }
}
