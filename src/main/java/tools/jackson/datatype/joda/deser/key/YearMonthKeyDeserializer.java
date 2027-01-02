package tools.jackson.datatype.joda.deser.key;

import org.joda.time.YearMonth;
import org.joda.time.format.DateTimeFormatter;

import tools.jackson.datatype.joda.cfg.FormatConfig;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationContext;

/**
 * Reads {@link YearMonth} Map keys.
 *
 * @since 3.4
 */
public class YearMonthKeyDeserializer extends JodaKeyDeserializer
{
    @Override
    protected Object deserialize(String key, DeserializationContext ctxt)
        throws JacksonException
    {
        final DateTimeFormatter parser = FormatConfig.DEFAULT_YEAR_MONTH_FORMAT.createParser(ctxt);
        return _parseKey(ctxt, YearMonth.class, key, k -> {
            final YearMonth value = YearMonth.parse(k, parser);
            _verifyYear(value.getYear());
            return value;
        });
    }
}
