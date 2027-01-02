package tools.jackson.datatype.joda;

import java.util.Map;

import org.junit.jupiter.api.Test;

import org.joda.time.*;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class MoreMapKeyTest extends JodaTestBase
{
    private final ObjectMapper MAPPER = mapperWithModule();

    @Test
    public void dateTimeZoneKeys() throws Exception
    {
        TypeReference<Map<DateTimeZone, Integer>> type = new TypeReference<>() { };
        _verifyKey(DateTimeZone.forID("Europe/Paris"), type);
        _verifyKey(DateTimeZone.forOffsetHoursMinutes(5, 30), type);
        _verifyKey(DateTimeZone.UTC, type);
        _verifyInvalid("Nowhere/Nothing", type);
    }

    @Test
    public void instantKeys() throws Exception
    {
        TypeReference<Map<Instant, Integer>> type = new TypeReference<>() { };
        _verifyKey(new Instant(1234567890L), type);
        _verifyInvalid("yesterday", type);
    }

    @Test
    public void intervalKeys() throws Exception
    {
        TypeReference<Map<Interval, Integer>> type = new TypeReference<>() { };
        _verifyKey(new Interval(1000L, 5000L, DateTimeZone.UTC), type);
        _verifyInvalid("1000", type);
        _verifyInvalid("2020-01-02T00:00Z/2020-01-01T00:00Z", type);
    }

    @Test
    public void yearMonthKeys() throws Exception
    {
        TypeReference<Map<YearMonth, Integer>> type = new TypeReference<>() { };
        _verifyKey(new YearMonth(2020, 2), type);
        _verifyInvalid("2020-13", type);
    }

    @Test
    public void monthDayKeys() throws Exception
    {
        TypeReference<Map<MonthDay, Integer>> type = new TypeReference<>() { };
        _verifyKey(new MonthDay(2, 29), type);
        _verifyInvalid("--02-30", type);
    }

    private <K> void _verifyKey(K key, TypeReference<Map<K, Integer>> type) throws Exception
    {
        String json = MAPPER.writeValueAsString(Map.of(key, 1));
        assertEquals(Map.of(key, 1), MAPPER.readValue(json, type));
    }

    private <K> void _verifyInvalid(String key, TypeReference<Map<K, Integer>> type)
    {
        assertThrows(InvalidFormatException.class,
                () -> MAPPER.readValue("{\"" + key + "\":1}", type));
    }
}
