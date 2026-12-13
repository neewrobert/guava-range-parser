package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeParseException;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.deser.std.StdDeserializer;

/**
 * Jackson 3 deserializer for Guava Range objects.
 *
 * <p>Deserializes Range objects from string notation (e.g., "[0..100)", "(-∞..+∞)"). The element
 * type is taken from the declared type, such as {@code Range<Integer>}, that the deserializer is
 * built for.
 *
 * <p>Empty and blank strings follow the mapper's coercion configuration: they are an error by
 * default and become {@code null} when coercion allows it, for example with {@code
 * DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT}. Arrays follow the mapper's array
 * settings, such as {@code DeserializationFeature.UNWRAP_SINGLE_VALUE_ARRAYS}.
 */
final class RangeDeserializer extends StdDeserializer<Range<?>> {

  private final RangeReader reader;

  RangeDeserializer(RangeParser parser, JavaType rangeType) {
    super(rangeType);
    this.reader = new RangeReader(parser, rangeType);
  }

  /** The deserializer is immutable and specific to one range type, so Jackson may cache it. */
  @Override
  public boolean isCachable() {
    return true;
  }

  @Override
  public Range<?> deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
    if (p.hasToken(JsonToken.START_ARRAY)) {
      // Honors UNWRAP_SINGLE_VALUE_ARRAYS and the empty-array coercion settings
      return _deserializeFromArray(p, ctxt);
    }
    if (!p.hasToken(JsonToken.VALUE_STRING)) {
      return (Range<?>) ctxt.handleUnexpectedToken(getValueType(ctxt), p);
    }
    String notation = p.getString();
    if (notation.trim().isEmpty() && isCoercedToNull(ctxt, notation)) {
      return null;
    }
    try {
      return reader.read(notation);
    } catch (RangeParseException e) {
      return handleInvalidNotation(ctxt, notation, e);
    }
  }

  /**
   * Asks the coercion configuration what an empty or blank string means. Only those are checked: a
   * string is the natural shape of a range, so other notation is never a coercion.
   */
  private boolean isCoercedToNull(DeserializationContext ctxt, String blank) {
    CoercionAction coercion = _checkFromStringCoercion(ctxt, blank);
    return coercion == CoercionAction.AsNull || coercion == CoercionAction.AsEmpty;
  }

  /**
   * Reports invalid notation through Jackson, so problem handlers can still recover, and keeps the
   * parse failure as the cause of the exception Jackson raises.
   */
  private Range<?> handleInvalidNotation(
      DeserializationContext ctxt, String notation, RangeParseException parseFailure) {
    try {
      return (Range<?>)
          ctxt.handleWeirdStringValue(handledType(), notation, "%s", parseFailure.getMessage());
    } catch (JacksonException e) {
      throw FailureCauses.attach(e, parseFailure);
    }
  }
}
