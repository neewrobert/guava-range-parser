package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeFormatter;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdScalarSerializer;

/**
 * Jackson 3 serializer for Guava Range objects.
 *
 * <p>Serializes Range objects to string notation (e.g., "[0..100)", "(-∞..+∞)"). The value is a
 * JSON string scalar, which is also how it is written with polymorphic type information and how it
 * is described to format visitors.
 */
final class RangeSerializer extends StdScalarSerializer<Range<?>> {

  private final RangeFormatter formatter;

  RangeSerializer(RangeFormatter formatter) {
    super(Range.class, false);
    this.formatter = formatter;
  }

  @Override
  public void serialize(Range<?> value, JsonGenerator gen, SerializationContext ctxt)
      throws JacksonException {
    gen.writeString(formatter.format(value));
  }
}
