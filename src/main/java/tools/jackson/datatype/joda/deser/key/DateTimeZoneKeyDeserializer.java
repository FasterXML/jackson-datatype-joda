package tools.jackson.datatype.joda.deser.key;

import org.joda.time.DateTimeZone;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationContext;

/**
 * Reads {@link DateTimeZone} Map keys: zone ids, such as {@code Europe/Paris}, and offsets.
 *
 * @since 3.4
 */
public class DateTimeZoneKeyDeserializer extends JodaKeyDeserializer
{
    @Override
    protected Object deserialize(String key, DeserializationContext ctxt)
        throws JacksonException
    {
        // `forID(null)` would give default zone, but keys are never `null`
        return _parseKey(ctxt, DateTimeZone.class, key, DateTimeZone::forID);
    }
}
