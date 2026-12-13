/**
 * Jackson 3 module for Guava Range string notation.
 *
 * <p>This package provides a module for Jackson 3 ({@code tools.jackson}) that serializes and
 * deserializes Guava {@link com.google.common.collect.Range} objects as string notation. For
 * Jackson 2 ({@code com.fasterxml.jackson}), use the {@code guava-range-parser-jackson} module.
 *
 * <pre>{@code
 * JsonMapper mapper = JsonMapper.builder()
 *     .addModule(new GuavaRangeParserModule())
 *     .build();
 * }</pre>
 *
 * @see io.github.neewrobert.guavarangeparser.jackson3.GuavaRangeParserModule
 */
package io.github.neewrobert.guavarangeparser.jackson3;
