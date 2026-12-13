package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeFormatter;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Jackson 3 serializer for Guava Range objects.
 *
 * <p>Serializes Range objects to string notation (e.g., "[0..100)", "(-∞..+∞)").
 */
class RangeSerializer extends ValueSerializer<Range<?>> {

  private final RangeFormatter formatter;

  RangeSerializer(RangeFormatter formatter) {
    this.formatter = formatter;
  }

  @Override
  public void serialize(Range<?> value, JsonGenerator gen, SerializationContext ctxt)
      throws JacksonException {
    gen.writeString(formatter.format(value));
  }
}
