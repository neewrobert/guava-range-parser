package io.github.neewrobert.guavarangeparser.jackson3;

import static java.util.Objects.requireNonNull;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.InfinityStyle;
import io.github.neewrobert.guavarangeparser.core.RangeFormatter;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import tools.jackson.core.Version;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleDeserializers;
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
 * @see io.github.neewrobert.guavarangeparser.core.RangeParser
 * @see io.github.neewrobert.guavarangeparser.core.RangeFormatter
 */
public final class GuavaRangeParserModule extends JacksonModule {

  private static final String MODULE_NAME = "guava-range-parser";

  @SuppressWarnings("unchecked")
  private static final Class<Range<?>> RANGE_TYPE = (Class<Range<?>>) (Class<?>) Range.class;

  private final InfinityStyle infinityStyle;
  private final RangeParser parser;

  /** Creates a module with the default infinity style and a strict parser. */
  public GuavaRangeParserModule() {
    this(InfinityStyle.SYMBOL, RangeParser.builder().build());
  }

  private GuavaRangeParserModule(InfinityStyle infinityStyle, RangeParser parser) {
    this.infinityStyle = infinityStyle;
    this.parser = parser;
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
    return Version.unknownVersion();
  }

  @Override
  public void setupModule(SetupContext context) {
    RangeFormatter formatter = RangeFormatter.builder().infinityStyle(infinityStyle).build();
    SimpleSerializers serializers = new SimpleSerializers();
    serializers.addSerializer(RANGE_TYPE, new RangeSerializer(formatter));
    context.addSerializers(serializers);

    SimpleDeserializers deserializers = new SimpleDeserializers();
    deserializers.addDeserializer(RANGE_TYPE, new RangeDeserializer(parser, null));
    context.addDeserializers(deserializers);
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

  /** Builder for creating configured {@link GuavaRangeParserModule} instances. */
  public static final class Builder {

    private InfinityStyle infinityStyle = InfinityStyle.SYMBOL;
    private RangeParser parser = RangeParser.builder().build();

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
