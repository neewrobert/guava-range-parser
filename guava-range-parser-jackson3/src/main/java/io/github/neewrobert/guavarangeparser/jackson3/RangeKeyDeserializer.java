package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeParseException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.KeyDeserializer;

/**
 * Jackson 3 key deserializer for Guava Range objects.
 *
 * <p>Reads map keys written in string notation, such as {@code {"[0..100)": ...}}.
 */
final class RangeKeyDeserializer extends KeyDeserializer {

  private final RangeReader reader;

  RangeKeyDeserializer(RangeReader reader) {
    this.reader = reader;
  }

  @Override
  public Object deserializeKey(String key, DeserializationContext ctxt) throws JacksonException {
    try {
      return reader.read(key);
    } catch (RangeParseException parseFailure) {
      try {
        return ctxt.handleWeirdKey(Range.class, key, "%s", parseFailure.getMessage());
      } catch (JacksonException e) {
        throw FailureCauses.attach(e, parseFailure);
      }
    }
  }
}
