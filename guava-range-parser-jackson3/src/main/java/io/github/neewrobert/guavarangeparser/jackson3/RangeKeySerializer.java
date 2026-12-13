package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeFormatter;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdSerializer;

/**
 * Jackson 3 key serializer for Guava Range objects.
 *
 * <p>Writes map keys in the same string notation, and with the same infinity style, as range
 * values.
 */
final class RangeKeySerializer extends StdSerializer<Range<?>> {

  private final RangeFormatter formatter;

  RangeKeySerializer(RangeFormatter formatter) {
    super(Range.class);
    this.formatter = formatter;
  }

  @Override
  public void serialize(Range<?> value, JsonGenerator gen, SerializationContext ctxt)
      throws JacksonException {
    gen.writeName(formatter.format(value));
  }
}
