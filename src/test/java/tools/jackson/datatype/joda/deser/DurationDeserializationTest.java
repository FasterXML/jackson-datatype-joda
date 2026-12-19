package tools.jackson.datatype.joda.deser;

import java.util.Map;

import org.joda.time.Duration;

import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.datatype.joda.JodaTestBase;

import static org.junit.jupiter.api.Assertions.*;

public class DurationDeserializationTest extends JodaTestBase
{
    private final static ObjectMapper MAPPER = mapperWithModule();

    @Test
    public void testDurationDeser() throws Exception
    {
        assertEquals(new Duration(1234), MAPPER.readValue("1234", Duration.class));
        assertEquals(new Duration(1234), MAPPER.readValue(q("PT1.234S"), Duration.class));
        // [datatype-joda#90]: Possibly support wider set of representations
        assertEquals(Duration.standardMinutes(60), MAPPER.readValue(q("PT1H"), Duration.class));
        assertEquals(Duration.standardMinutes(4 * 60 + 30),
                MAPPER.readValue(q("PT4H30M"), Duration.class));

        Duration d = new Duration(5513);
        assertEquals(d, MAPPER.readValue(MAPPER.writeValueAsString(d), Duration.class));

        verifyReadFromEmptyString(Duration.class);
    }

    @Test
    public void testDurationFailsDeserializingUnexpectedType() throws Exception
    {
        verifyReadFails(MismatchedInputException.class, MAPPER, "{\"foo\":1234}", Duration.class,
                "Cannot deserialize value of type `org.joda.time.Duration`", "from Object value");
    }

    @Test
    public void testDurationDeserFromIntWithTypeInfo() throws Exception
    {
        ObjectMapper mapper = mapperWithModuleBuilder()
                .addMixIn(Duration.class, MixinForPolymorphism.class)
                .build();
        assertEquals(new Duration(1234),
                mapper.readValue("[\"org.joda.time.Duration\",1234]", Duration.class));
    }

    @Test
    public void testDurationKeyDeserialize() throws Exception
    {
        final Map<Duration,?> map = MAPPER.readValue(a2q("{'PT60s':0,'PT4H30M':0}"),
                new TypeReference<Map<Duration, String>>() { });
        assertEquals(2, map.size());
        assertTrue(map.containsKey(Duration.standardMinutes(1L)));
        assertTrue(map.containsKey(Duration.standardMinutes(4 * 60 + 30)));
    }
}
