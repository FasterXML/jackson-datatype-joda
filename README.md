[Jackson](../../../jackson) datatype module (jar)
to support JSON serialization (writing JSON) and deserialization (reading from JSON)
of
[Joda](http://joda-time.sourceforge.net/) data types, such as `DateTime`.

## Status

[![Build Status](https://travis-ci.org/FasterXML/jackson-datatype-joda.svg)](https://travis-ci.org/FasterXML/jackson-datatype-joda)
[![Maven Central](https://img.shields.io/maven-central/v/tools.jackson.datatype/jackson-datatype-joda.svg)](https://central.sonatype.com/artifact/tools.jackson.datatype/jackson-datatype-joda)
[![Javadoc](https://javadoc.io/badge/tools.jackson.datatype/jackson-datatype-joda.svg)](https://www.javadoc.io/doc/tools.jackson.datatype/jackson-datatype-joda)
[![codecov.io](https://codecov.io/github/FasterXML/jackson-datatype-joda/branch/3.x/graph/badge.svg)](https://codecov.io/github/FasterXML/jackson-datatype-joda/tree/3.x)

Module has been production-ready since version 2.0, and offers relatively extensive support for Joda datatypes.
Contributions are always welcome -- not all types are yet supported; and we may want to support even wider alternative
formats on input side.

## License

[Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0.txt)

## Usage

Since this module extends basic [Jackson databind](../../../jackson-databind) functionality, you may want to check out
documentation at [Jackson-docs](../../../jackson-docs) first.

### Maven dependency

To use module on Maven-based projects, use following dependency:

```xml
<dependency>
  <groupId>tools.jackson.datatype</groupId>
  <artifactId>jackson-datatype-joda</artifactId>
  <version>3.3.1</version>
</dependency>    
```

(or whatever version is most up-to-date at the moment)

### Registering module

To use Joda datatypes with Jackson, you will first need to register the module first (same as
with all Jackson datatype modules):

```java
ObjectMapper mapper = JsonMapper.builder().addModule(new JodaModule()).build();
```

Using older style (2.x -- is being phased out):
```java
ObjectMapper mapper = new ObjectMapper();
mapper.registerModule(new JodaModule());
```

### Reading and Writing Joda types

After registering Joda module, [Jackson Databind](../../../jackson-databind) will be able to write values
of supported Joda types as JSON (and other formats Jackson supports), and read Joda values
from same formats.

With JSON, for example, following would work

```java
public class Bean {
  public DateTime start;
}

final String INPUT_JSON = "{\"start\" : \"1972-12-28T12:00:01.000Z\"}";
Bean bean = mapper.readValue(INPUT_JSON, Bean.class);
```

and property `start` of Bean would have expected `DateTime` value.

Conversely, you can produce JSON (and other supported formats) simply with:

```java
String json = mapper.writeValueAsString(bean);
Assert.assertEquals(INPUT_JSON, json);
```

## Compatibility

Module works with Joda version 2.10 (as of Jackson 3.0) and higher (CI tests compatibility since module version 2.14), even if it declares dependency to a newer version.
This means that it is possible to use with older version by using Maven dependency override.

## More

See [Wiki](../../wiki) for more information (javadocs, downloads).
