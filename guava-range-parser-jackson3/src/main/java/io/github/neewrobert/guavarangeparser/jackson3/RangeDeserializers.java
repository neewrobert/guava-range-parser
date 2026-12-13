package io.github.neewrobert.guavarangeparser.jackson3;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.KeyDeserializer;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.Deserializers;
import tools.jackson.databind.deser.KeyDeserializers;

/**
 * Provides the value and key deserializers for Guava Range types.
 *
 * <p>Each deserializer is built from the full type Jackson looks up, such as {@code
 * Range<Integer>}, so it knows its element type from the start.
 */
final class RangeDeserializers extends Deserializers.Base implements KeyDeserializers {

  private final RangeParser parser;

  RangeDeserializers(RangeParser parser) {
    this.parser = parser;
  }

  @Override
  public ValueDeserializer<?> findBeanDeserializer(
      JavaType type, DeserializationConfig config, BeanDescription.Supplier beanDescRef) {
    return type.hasRawClass(Range.class) ? new RangeDeserializer(parser, type) : null;
  }

  @Override
  public KeyDeserializer findKeyDeserializer(
      JavaType type, DeserializationConfig config, BeanDescription.Supplier beanDescRef) {
    return type.hasRawClass(Range.class)
        ? new RangeKeyDeserializer(new RangeReader(parser, type))
        : null;
  }

  @Override
  public boolean hasDeserializerFor(DeserializationConfig config, Class<?> valueType) {
    return valueType == Range.class;
  }
}
