package io.github.neewrobert.guavarangeparser.jackson;

import static java.util.Objects.requireNonNull;

import com.fasterxml.jackson.core.Version;
import com.fasterxml.jackson.databind.Module;
import io.github.neewrobert.guavarangeparser.core.InfinityStyle;
import io.github.neewrobert.guavarangeparser.core.RangeParser;

/**
 * Jackson module for Guava Range string notation serialization/deserialization.
 *
 * <p>This module allows Jackson to serialize and deserialize Guava Range objects using the standard
 * mathematical interval notation (e.g., "[0..100)", "(-∞..+∞)").
 *
 * <p>Example usage:
 *
 * <pre>{@code
 * ObjectMapper mapper = new ObjectMapper()
 *     .registerModule(new GuavaRangeParserModule());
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
 * <p>For JSON object format (e.g., {@code {"lowerEndpoint":0,"upperEndpoint":100,...}}), use
 * Jackson's {@code jackson-datatype-guava} module instead.
 *
 * @see io.github.neewrobert.guavarangeparser.core.RangeParser
 * @see io.github.neewrobert.guavarangeparser.core.RangeFormatter
 */
public class GuavaRangeParserModule extends Module {

  private static final String MODULE_NAME = "guava-range-parser";

  private final InfinityStyle infinityStyle;
  private final RangeParser parser;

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
    context.addSerializers(new RangeSerializers(infinityStyle));
    context.addDeserializers(new RangeDeserializers(parser));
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
