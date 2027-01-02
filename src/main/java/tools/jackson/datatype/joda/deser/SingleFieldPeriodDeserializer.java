package tools.jackson.datatype.joda.deser;

import java.util.function.IntFunction;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;

import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.type.LogicalType;

/**
 * Deserializer for Joda single-field periods, such as {@link org.joda.time.Days}:
 * they are written as JSON Numbers, and read same as {@code Integer} values.
 *
 * @since 3.4
 */
public class SingleFieldPeriodDeserializer<T> extends JodaDeserializerBase<T>
{
    private final IntFunction<T> _factory;

    public SingleFieldPeriodDeserializer(Class<T> type, IntFunction<T> factory) {
        super(type);
        _factory = factory;
    }

    @Override
    public LogicalType logicalType() {
        return LogicalType.Integer;
    }

    @Override
    public T deserialize(JsonParser p, DeserializationContext ctxt)
        throws JacksonException
    {
        if (p.isExpectedNumberIntToken()) {
            return _factory.apply(p.getIntValue());
        }
        // Coercions from String, floating-point number and such, if allowed
        final Integer value = _parseInteger(p, ctxt, handledType());
        return (value == null) ? null : _factory.apply(value);
    }
}
