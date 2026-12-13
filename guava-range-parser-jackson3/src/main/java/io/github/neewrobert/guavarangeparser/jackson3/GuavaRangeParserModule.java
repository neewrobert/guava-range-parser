package io.github.neewrobert.guavarangeparser.jackson3;

import static java.util.Objects.requireNonNull;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.InfinityStyle;
import io.github.neewrobert.guavarangeparser.core.RangeFormatter;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidObjectException;
import java.io.NotSerializableException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamException;
import java.io.Serial;
import java.io.Serializable;
import java.util.Properties;
import tools.jackson.core.Version;
import tools.jackson.core.util.VersionUtil;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleSerializers;

/**
 * Jackson 3 module for Guava Range string notation serialization/deserialization.
 *
 * <p>This module allows Jackson 3 ({@code tools.jackson}) to serialize and deserialize Guava Range
 * objects using the standard mathematical interval notation (e.g., "[0..100)", "(-∞..+∞)"). It is
 * the module to use on Spring Boot 4, which auto-configures Jackson 3.
 *
 * <p>Example usage:
 *
 * <pre>{@code
 * JsonMapper mapper = JsonMapper.builder()
 *     .addModule(new GuavaRangeParserModule())
 *     .build();
 *
 * // Deserialize from string notation
 * Range<Integer> range = mapper.readValue("\"[0..100)\"", new TypeReference<Range<Integer>>() {});
 *
 * // Serialize to string notation
 * String json = mapper.writeValueAsString(Range.closedOpen(0, 100));
 * // Returns: "[0..100)"
 * }</pre>
 *
 * <p>By default, ranges are read with a strict parser that knows the built-in types. To read
 * lenient notation or ranges of your own types, pass a configured parser:
 *
 * <pre>{@code
 * GuavaRangeParserModule module = GuavaRangeParserModule.builder()
 *     .parser(RangeParser.builder().lenient(true).registerType(Money.class, Money::parse).build())
 *     .build();
 * }</pre>
 *
 * <p>Ranges are also supported as map keys, written in the same notation as values.
 *
 * <p><b>Polymorphic typing.</b> A range is written as a typed string scalar when type information
 * is requested, for example under default typing. Reading it back needs a declared element type:
 * the type id only names the raw {@code Range} class, so a range read into an {@code Object}-typed
 * slot fails with a "No type adapter registered" error.
 *
 * <p><b>Java serialization.</b> Jackson 3 keeps registered modules in the serializable state of a
 * mapper. A module that uses the default parser is serializable, so such a mapper can be
 * serialized. A module built with a custom {@link Builder#parser(RangeParser) parser} is not,
 * because a parser holds arbitrary type adapters; serializing it fails with a {@link
 * NotSerializableException}.
 *
 * @see io.github.neewrobert.guavarangeparser.core.RangeParser
 * @see io.github.neewrobert.guavarangeparser.core.RangeFormatter
 */
public final class GuavaRangeParserModule extends JacksonModule implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  private static final String MODULE_NAME = "guava-range-parser";
  private static final String GROUP_ID = "io.github.neewrobert";
  private static final String ARTIFACT_ID = "guava-range-parser-jackson3";
  private static final Version VERSION =
      readVersion(GuavaRangeParserModule.class.getResourceAsStream("version.properties"));

  @SuppressWarnings("unchecked")
  private static final Class<Range<?>> RANGE_TYPE = (Class<Range<?>>) (Class<?>) Range.class;

  private final InfinityStyle infinityStyle;
  private final transient RangeParser parser;
  private final boolean customParser;

  /** Creates a module with the default infinity style and a strict parser. */
  public GuavaRangeParserModule() {
    this(InfinityStyle.SYMBOL, null);
  }

  private GuavaRangeParserModule(InfinityStyle infinityStyle, RangeParser customParser) {
    this.infinityStyle = infinityStyle;
    this.customParser = customParser != null;
    this.parser = this.customParser ? customParser : RangeParser.builder().build();
  }

  /**
   * Creates a new builder for configuring the module.
   *
   * @return a new builder
   */
  public static Builder builder() {
    return new Builder();
  }

  @Override
  public String getModuleName() {
    return MODULE_NAME;
  }

  @Override
  public Version version() {
    return VERSION;
  }

  @Override
  public void setupModule(SetupContext context) {
    RangeFormatter formatter = RangeFormatter.builder().infinityStyle(infinityStyle).build();
    context.addSerializers(
        new SimpleSerializers().addSerializer(RANGE_TYPE, new RangeSerializer(formatter)));
    context.addKeySerializers(
        new SimpleSerializers().addSerializer(RANGE_TYPE, new RangeKeySerializer(formatter)));

    RangeDeserializers deserializers = new RangeDeserializers(parser);
    context.addDeserializers(deserializers);
    context.addKeyDeserializers(deserializers);
  }

  /**
   * Returns the configured infinity style.
   *
   * @return the infinity style
   */
  public InfinityStyle getInfinityStyle() {
    return infinityStyle;
  }

  /**
   * Returns the parser used to read ranges.
   *
   * @return the parser
   */
  public RangeParser getParser() {
    return parser;
  }

  /**
   * Reads the module version from its properties resource. The version is informational, so a
   * resource that is missing or unreadable, for example after the jar was repackaged, gives the
   * unknown version instead of failing to load the module.
   *
   * @param resource the properties resource, or {@code null} if it is missing
   * @return the version, or the unknown version if it cannot be read
   */
  static Version readVersion(InputStream resource) {
    if (resource == null) {
      return Version.unknownVersion();
    }
    Properties properties = new Properties();
    try (resource) {
      properties.load(resource);
    } catch (IOException e) {
      return Version.unknownVersion();
    }
    return VersionUtil.parseVersion(properties.getProperty("version"), GROUP_ID, ARTIFACT_ID);
  }

  /**
   * Replaces the module with its configuration when it is serialized. The parser is rebuilt on
   * deserialization, which is only possible for the default one.
   */
  @Serial
  private Object writeReplace() throws ObjectStreamException {
    if (customParser) {
      throw new NotSerializableException(
          GuavaRangeParserModule.class.getName()
              + " with a custom RangeParser; only a module using the default parser is"
              + " serializable");
    }
    return new SerializedForm(infinityStyle);
  }

  /**
   * Rejects a stream that names this class directly. A module is only ever written as its {@link
   * SerializedForm}, so such a stream is forged and would yield a module without a parser.
   */
  @Serial
  private void readObject(ObjectInputStream in) throws InvalidObjectException {
    throw new InvalidObjectException(
        GuavaRangeParserModule.class.getName() + " must be deserialized from its serialized form");
  }

  private record SerializedForm(InfinityStyle infinityStyle) implements Serializable {

    @Serial
    private Object readResolve() {
      return builder().infinityStyle(infinityStyle).build();
    }
  }

  /** Builder for creating configured {@link GuavaRangeParserModule} instances. */
  public static final class Builder {

    private InfinityStyle infinityStyle = InfinityStyle.SYMBOL;
    private RangeParser parser;

    private Builder() {}

    /**
     * Sets the infinity style for output.
     *
     * @param infinityStyle the infinity style
     * @return this builder
     */
    public Builder infinityStyle(InfinityStyle infinityStyle) {
      this.infinityStyle = requireNonNull(infinityStyle, "infinityStyle must not be null");
      return this;
    }

    /**
     * Sets the parser used to read ranges. Use it to enable lenient mode or to register type
     * adapters for your own types. Defaults to a strict parser with the built-in types.
     *
     * @param parser the parser
     * @return this builder
     */
    public Builder parser(RangeParser parser) {
      this.parser = requireNonNull(parser, "parser must not be null");
      return this;
    }

    /**
     * Builds the configured module.
     *
     * @return a new module instance
     */
    public GuavaRangeParserModule build() {
      return new GuavaRangeParserModule(infinityStyle, parser);
    }
  }
}
