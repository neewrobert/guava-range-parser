package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import tools.jackson.databind.JavaType;

/**
 * Parses range notation for one declared {@code Range<T>} type.
 *
 * <p>The element type comes from the type Jackson asks a deserializer for, so it is known when the
 * deserializer is built and does not depend on later contextualization. A raw {@code Range} has no
 * element type and resolves to {@code Object}, for which no type adapter exists.
 */
final class RangeReader {

  private final RangeParser parser;
  private final Class<?> elementClass;

  RangeReader(RangeParser parser, JavaType rangeType) {
    this.parser = parser;
    this.elementClass = rangeType.containedTypeOrUnknown(0).getRawClass();
  }

  /**
   * Parses the notation into a range of the declared element type.
   *
   * @param notation the range notation
   * @return the parsed range
   * @throws io.github.neewrobert.guavarangeparser.core.RangeParseException if the notation is not a
   *     valid range of the element type
   */
  Range<?> read(String notation) {
    return parse(notation);
  }

  @SuppressWarnings("unchecked")
  private <T extends Comparable<?>> Range<T> parse(String notation) {
    return parser.parseRange(notation, (Class<T>) elementClass);
  }
}
