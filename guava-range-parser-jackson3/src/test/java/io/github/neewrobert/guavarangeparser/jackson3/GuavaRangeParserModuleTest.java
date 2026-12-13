package io.github.neewrobert.guavarangeparser.jackson3;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.InfinityStyle;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

class GuavaRangeParserModuleTest {

  private static JsonMapper mapperWith(GuavaRangeParserModule module) {
    return JsonMapper.builder().addModule(module).build();
  }

  @Nested
  class ModuleConfiguration {

    @Test
    void defaultModuleHasSymbolInfinityStyle() {
      GuavaRangeParserModule module = new GuavaRangeParserModule();
      assertThat(module.getInfinityStyle()).isEqualTo(InfinityStyle.SYMBOL);
    }

    @Test
    void defaultModuleHasParser() {
      GuavaRangeParserModule module = new GuavaRangeParserModule();
      assertThat(module.getParser()).isNotNull();
    }

    @Test
    void builderConfiguresInfinityStyle() {
      GuavaRangeParserModule module =
          GuavaRangeParserModule.builder().infinityStyle(InfinityStyle.WORD_FULL).build();
      assertThat(module.getInfinityStyle()).isEqualTo(InfinityStyle.WORD_FULL);
    }

    @Test
    void builderConfiguresParser() {
      RangeParser parser = RangeParser.builder().lenient(true).build();
      GuavaRangeParserModule module = GuavaRangeParserModule.builder().parser(parser).build();
      assertThat(module.getParser()).isSameAs(parser);
    }

    @Test
    void builderRejectsNullInfinityStyle() {
      assertThatThrownBy(() -> GuavaRangeParserModule.builder().infinityStyle(null))
          .isInstanceOf(NullPointerException.class)
          .hasMessage("infinityStyle must not be null");
    }

    @Test
    void builderRejectsNullParser() {
      assertThatThrownBy(() -> GuavaRangeParserModule.builder().parser(null))
          .isInstanceOf(NullPointerException.class)
          .hasMessage("parser must not be null");
    }

    @Test
    void moduleHasCorrectName() {
      GuavaRangeParserModule module = new GuavaRangeParserModule();
      assertThat(module.getModuleName()).isEqualTo("guava-range-parser");
    }

    @Test
    void moduleReportsItsArtifactVersion() {
      var version = new GuavaRangeParserModule().version();
      assertThat(version.isUnknownVersion()).isFalse();
      assertThat(version.getGroupId()).isEqualTo("io.github.neewrobert");
      assertThat(version.getArtifactId()).isEqualTo("guava-range-parser-jackson3");
      assertThat(version.toString()).matches("\\d+\\.\\d+\\.\\d+.*");
      // An unfiltered ${project.version} placeholder would parse as 0.0.0
      assertThat(version.toString()).isNotEqualTo("0.0.0");
    }

    @Test
    void versionIsUnknownWhenResourceIsMissing() {
      assertThat(GuavaRangeParserModule.readVersion(null).isUnknownVersion()).isTrue();
    }

    @Test
    void versionIsUnknownWhenResourceIsUnreadable() throws IOException {
      InputStream unreadable = InputStream.nullInputStream();
      unreadable.close(); // reading a closed stream throws IOException
      assertThat(GuavaRangeParserModule.readVersion(unreadable).isUnknownVersion()).isTrue();
    }

    @Test
    void versionIsReadFromResource() {
      InputStream resource = new ByteArrayInputStream("version=1.2.3".getBytes(UTF_8));
      assertThat(GuavaRangeParserModule.readVersion(resource).toString()).isEqualTo("1.2.3");
    }
  }

  @Nested
  class Serialization {

    private final JsonMapper mapper = mapperWith(new GuavaRangeParserModule());

    @Test
    void serializeClosedRange() {
      assertThat(mapper.writeValueAsString(Range.closed(0, 100))).isEqualTo("\"[0..100]\"");
    }

    @Test
    void serializeOpenRange() {
      assertThat(mapper.writeValueAsString(Range.open(0, 100))).isEqualTo("\"(0..100)\"");
    }

    @Test
    void serializeClosedOpenRange() {
      assertThat(mapper.writeValueAsString(Range.closedOpen(0, 100))).isEqualTo("\"[0..100)\"");
    }

    @Test
    void serializeOpenClosedRange() {
      assertThat(mapper.writeValueAsString(Range.openClosed(0, 100))).isEqualTo("\"(0..100]\"");
    }

    @Test
    void serializeAtLeastRange() {
      assertThat(mapper.writeValueAsString(Range.atLeast(100))).isEqualTo("\"[100..+∞)\"");
    }

    @Test
    void serializeLessThanRange() {
      assertThat(mapper.writeValueAsString(Range.lessThan(100))).isEqualTo("\"(-∞..100)\"");
    }

    @Test
    void serializeAllRange() {
      assertThat(mapper.writeValueAsString(Range.<Integer>all())).isEqualTo("\"(-∞..+∞)\"");
    }

    @Test
    void serializeStringRange() {
      assertThat(mapper.writeValueAsString(Range.closed("a", "z"))).isEqualTo("\"[a..z]\"");
    }

    @Test
    void serializeWithConfiguredInfinityStyle() {
      GuavaRangeParserModule module =
          GuavaRangeParserModule.builder().infinityStyle(InfinityStyle.WORD_LOWER).build();
      JsonMapper wordMapper = mapperWith(module);
      assertThat(wordMapper.writeValueAsString(Range.atLeast(100))).isEqualTo("\"[100..+inf)\"");
    }
  }

  @Nested
  class Deserialization {

    private final JsonMapper mapper = mapperWith(new GuavaRangeParserModule());

    @Test
    void deserializeClosedRange() {
      Range<Integer> range = mapper.readValue("\"[0..100]\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.closed(0, 100));
    }

    @Test
    void deserializeClosedOpenRange() {
      Range<Integer> range = mapper.readValue("\"[0..100)\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.closedOpen(0, 100));
    }

    @Test
    void deserializeAtLeastRange() {
      Range<Integer> range = mapper.readValue("\"[100..+∞)\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.atLeast(100));
    }

    @Test
    void deserializeAllRange() {
      Range<Integer> range = mapper.readValue("\"(-∞..+∞)\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.all());
    }

    @Test
    void deserializeWithInfVariant() {
      Range<Integer> range = mapper.readValue("\"[100..+inf)\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.atLeast(100));
    }

    @Test
    void deserializeLongRange() {
      Range<Long> range = mapper.readValue("\"[0..9999999999]\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.closed(0L, 9999999999L));
    }

    @Test
    void deserializeLocalDateRange() {
      Range<LocalDate> range =
          mapper.readValue("\"[2024-01-01..2024-12-31]\"", new TypeReference<>() {});
      assertThat(range)
          .isEqualTo(Range.closed(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31)));
    }

    @Test
    void deserializeDurationRange() {
      Range<Duration> range = mapper.readValue("\"[PT1H..PT24H)\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.closedOpen(Duration.ofHours(1), Duration.ofHours(24)));
    }

    @Test
    void deserializeNullValue() {
      Range<Integer> range = mapper.readValue("null", new TypeReference<>() {});
      assertThat(range).isNull();
    }

    @Test
    void deserializeListOfRanges() {
      List<Range<Integer>> ranges =
          mapper.readValue("[\"[0..10)\",\"[20..30)\"]", new TypeReference<>() {});
      assertThat(ranges).containsExactly(Range.closedOpen(0, 10), Range.closedOpen(20, 30));
    }
  }

  @Nested
  class RoundTrip {

    private final JsonMapper mapper = mapperWith(new GuavaRangeParserModule());

    @Test
    void roundTripClosedRange() {
      Range<Integer> original = Range.closed(0, 100);
      String json = mapper.writeValueAsString(original);
      Range<Integer> deserialized = mapper.readValue(json, new TypeReference<>() {});
      assertThat(deserialized).isEqualTo(original);
    }

    @Test
    void roundTripAtMostRange() {
      Range<Double> original = Range.atMost(99.5);
      String json = mapper.writeValueAsString(original);
      Range<Double> deserialized = mapper.readValue(json, new TypeReference<>() {});
      assertThat(deserialized).isEqualTo(original);
    }
  }

  @Nested
  class PojoSerialization {

    private final JsonMapper mapper = mapperWith(new GuavaRangeParserModule());

    @Test
    void serializePojoWithRange() {
      String json = mapper.writeValueAsString(new PriceFilter(Range.closedOpen(10, 100)));
      assertThat(json).isEqualTo("{\"priceRange\":\"[10..100)\"}");
    }

    @Test
    void deserializePojoWithRange() {
      PriceFilter filter = mapper.readValue("{\"priceRange\":\"[10..100)\"}", PriceFilter.class);
      assertThat(filter.priceRange()).isEqualTo(Range.closedOpen(10, 100));
    }

    record PriceFilter(Range<Integer> priceRange) {}
  }

  @Nested
  class ErrorHandling {

    private final JsonMapper mapper = mapperWith(new GuavaRangeParserModule());

    @Test
    void throwsOnInvalidFormat() {
      assertThatThrownBy(
              () -> mapper.readValue("\"invalid\"", new TypeReference<Range<Integer>>() {}))
          .isInstanceOf(InvalidFormatException.class)
          .hasMessageContaining("Invalid range format");
    }

    @Test
    void throwsOnInvalidNumber() {
      assertThatThrownBy(
              () -> mapper.readValue("\"[abc..100)\"", new TypeReference<Range<Integer>>() {}))
          .isInstanceOf(InvalidFormatException.class);
    }

    @Test
    void throwsOnNumberToken() {
      assertThatThrownBy(() -> mapper.readValue("123", new TypeReference<Range<Integer>>() {}))
          .isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void throwsOnJsonObjectFormat() {
      String json = "{\"lowerEndpoint\":0,\"upperEndpoint\":100}";
      assertThatThrownBy(() -> mapper.readValue(json, new TypeReference<Range<Integer>>() {}))
          .isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void throwsOnRawRangeType() {
      assertThatThrownBy(() -> mapper.readValue("\"[0..100]\"", Range.class))
          .isInstanceOf(InvalidFormatException.class)
          .hasMessageContaining("No type adapter registered for");
    }

    @Test
    void throwsOnInvalidNotationInPojo() {
      String json = "{\"quantity\":\"not-a-valid-range\"}";
      assertThatThrownBy(() -> mapper.readValue(json, Stock.class))
          .isInstanceOf(InvalidFormatException.class)
          .hasMessageContaining("Invalid range format");
    }

    record Stock(Range<Integer> quantity) {}
  }

  @Nested
  class ConfiguredParser {

    @Test
    void defaultModuleRejectsBracketLessNotation() {
      JsonMapper mapper = mapperWith(new GuavaRangeParserModule());
      assertThatThrownBy(
              () -> mapper.readValue("\"0..100\"", new TypeReference<Range<Integer>>() {}))
          .isInstanceOf(InvalidFormatException.class);
    }

    @Test
    void lenientParserAcceptsBracketLessNotation() {
      JsonMapper mapper = mapperWithParser(RangeParser.builder().lenient(true).build());
      Range<Integer> range = mapper.readValue("\"0..100\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.closedOpen(0, 100));
    }

    @Test
    void defaultModuleRejectsUnregisteredType() {
      JsonMapper mapper = mapperWith(new GuavaRangeParserModule());
      assertThatThrownBy(
              () -> mapper.readValue("\"[v1..v3]\"", new TypeReference<Range<Version>>() {}))
          .isInstanceOf(InvalidFormatException.class)
          .hasMessageContaining("No type adapter registered for");
    }

    @Test
    void customTypeAdapterIsUsed() {
      JsonMapper mapper = mapperWithParser(versionParser());
      Range<Version> range = mapper.readValue("\"[v1..v3]\"", new TypeReference<>() {});
      assertThat(range).isEqualTo(Range.closed(new Version(1), new Version(3)));
    }

    @Test
    void customTypeAdapterAppliesToPojoFields() {
      JsonMapper mapper = mapperWithParser(versionParser());
      Release release = mapper.readValue("{\"supported\":\"[v2..+∞)\"}", Release.class);
      assertThat(release.supported()).isEqualTo(Range.atLeast(new Version(2)));
    }

    @Test
    void customTypeRoundTrips() {
      JsonMapper mapper = mapperWithParser(versionParser());
      Range<Version> original = Range.closedOpen(new Version(1), new Version(4));
      String json = mapper.writeValueAsString(original);
      Range<Version> deserialized = mapper.readValue(json, new TypeReference<>() {});
      assertThat(json).isEqualTo("\"[v1..v4)\"");
      assertThat(deserialized).isEqualTo(original);
    }

    private static JsonMapper mapperWithParser(RangeParser parser) {
      return mapperWith(GuavaRangeParserModule.builder().parser(parser).build());
    }

    private static RangeParser versionParser() {
      return RangeParser.builder().registerType(Version.class, Version::parse).build();
    }

    record Version(int major) implements Comparable<Version> {

      static Version parse(String value) {
        return new Version(Integer.parseInt(value.substring(1)));
      }

      @Override
      public int compareTo(Version other) {
        return Integer.compare(major, other.major);
      }

      @Override
      public String toString() {
        return "v" + major;
      }
    }

    record Release(Range<Version> supported) {}
  }
}
