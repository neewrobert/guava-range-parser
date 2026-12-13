package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeParseException;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;

/**
 * Jackson 3 deserializer for Guava Range objects.
 *
 * <p>Deserializes Range objects from string notation (e.g., "[0..100)", "(-∞..+∞)"). The element
 * type is taken from the declared type, such as {@code Range<Integer>}, when Jackson contextualizes
 * the deserializer.
 */
class RangeDeserializer extends ValueDeserializer<Range<?>> {

  private final RangeParser parser;
  private final JavaType elementType;

  RangeDeserializer(RangeParser parser, JavaType elementType) {
    this.parser = parser;
    this.elementType = elementType;
  }

  @Override
  public ValueDeserializer<?> createContextual(DeserializationContext ctxt, BeanProperty property) {
    JavaType type = ctxt.getContextualType();
    if (type != null && type.containedTypeCount() > 0) {
      return new RangeDeserializer(parser, type.containedType(0));
    }
    return this;
  }

  @Override
  public Range<?> deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
    if (p.currentToken() != JsonToken.VALUE_STRING) {
      return (Range<?>) ctxt.handleUnexpectedToken(Range.class, p);
    }
    String notation = p.getString();
    Class<?> rawClass = elementType == null ? Object.class : elementType.getRawClass();
    try {
      return parse(notation, rawClass);
    } catch (RangeParseException e) {
      return (Range<?>) ctxt.handleWeirdStringValue(Range.class, notation, e.getMessage());
    }
  }

  @SuppressWarnings("unchecked")
  private <T extends Comparable<?>> Range<T> parse(String notation, Class<?> rawClass) {
    return parser.parseRange(notation, (Class<T>) rawClass);
  }
}
