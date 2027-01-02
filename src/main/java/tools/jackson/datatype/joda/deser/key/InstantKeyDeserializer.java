package tools.jackson.datatype.joda.deser.key;

import org.joda.time.Instant;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationContext;

/**
 * Reads {@link Instant} Map keys, same as {@link DateTimeKeyDeserializer}.
 *
 * @since 3.4
 */
public class InstantKeyDeserializer extends JodaKeyDeserializer
{
    private final DateTimeKeyDeserializer _delegate = new DateTimeKeyDeserializer();

    @Override
    protected Object deserialize(String key, DeserializationContext ctxt)
        throws JacksonException
    {
        final org.joda.time.DateTime value = _delegate.deserialize(key, ctxt);
        // `null` if problem handler chose it
        return (value == null) ? null : value.toInstant();
    }
}
