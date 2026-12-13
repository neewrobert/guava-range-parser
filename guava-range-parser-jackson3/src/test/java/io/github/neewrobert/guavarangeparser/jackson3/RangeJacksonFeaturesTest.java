package io.github.neewrobert.guavarangeparser.jackson3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.collect.Range;
import io.github.neewrobert.guavarangeparser.core.InfinityStyle;
import io.github.neewrobert.guavarangeparser.core.RangeFormatter;
import io.github.neewrobert.guavarangeparser.core.RangeParseException;
import io.github.neewrobert.guavarangeparser.core.RangeParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.NotSerializableException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DefaultTyping;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.deser.DeserializationProblemHandler;
import tools.jackson.databind.deser.ValueDeserializerModifier;
import tools.jackson.databind.deser.std.DelegatingDeserializer;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsonFormatVisitors.JsonAnyFormatVisitor;
import tools.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper;
import tools.jackson.databind.jsonFormatVisitors.JsonStringFormatVisitor;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.module.SimpleModule;

/** Covers how the module behaves with the Jackson features around a plain read or write. */
class RangeJacksonFeaturesTest {

  private static final TypeReference<Range<Integer>> INT_RANGE = new TypeReference<>() {};

  private static JsonMapper.Builder builderWithModule() {
    return JsonMapper.builder().addModule(new GuavaRangeParserModule());
  }

  record Holder(Range<Integer> range) {}

  @Nested
  class WrappedDeserializers {

    @Test
    void readsThroughDelegatingDeserializer() {
      JsonMapper mapper = mapperWrappingDeserializersIn(Delegating::new);
      assertThat(mapper.readValue("\"[1..2]\"", INT_RANGE)).isEqualTo(Range.closed(1, 2));
    }

    @Test
    void readsPojoFieldThroughDelegatingDeserializer() {
      JsonMapper mapper = mapperWrappingDeserializersIn(Delegating::new);
      Holder holder = mapper.readValue("{\"range\":\"[1..2]\"}", Holder.class);
      assertThat(holder.range()).isEqualTo(Range.closed(1, 2));
    }

    @Test
    void readsThroughWrapperThatOnlyForwardsDeserialize() {
      JsonMapper mapper = mapperWrappingDeserializersIn(Forwarding::new);
      assertThat(mapper.readValue("\"[1..2]\"", INT_RANGE)).isEqualTo(Range.closed(1, 2));
    }

    @Test
    void deserializerReportsRangeAsHandledType() {
      JavaType type = JsonMapper.shared().constructType(INT_RANGE);
      RangeDeserializer deserializer = new RangeDeserializer(RangeParser.builder().build(), type);
      assertThat(deserializer.handledType()).isEqualTo(Range.class);
    }

    @Test
    void deserializerIsCachable() {
      JavaType type = JsonMapper.shared().constructType(INT_RANGE);
      assertThat(new RangeDeserializer(RangeParser.builder().build(), type).isCachable()).isTrue();
    }

    @Test
    void serializersReportRangeAsHandledType() {
      RangeFormatter formatter = RangeFormatter.builder().build();
      assertThat(new RangeSerializer(formatter).handledType()).isEqualTo(Range.class);
      assertThat(new RangeKeySerializer(formatter).handledType()).isEqualTo(Range.class);
    }

    @Test
    void claimsOnlyRangeForPolymorphicValidation() {
      RangeDeserializers deserializers = new RangeDeserializers(RangeParser.builder().build());
      assertThat(deserializers.hasDeserializerFor(null, Range.class)).isTrue();
      assertThat(deserializers.hasDeserializerFor(null, String.class)).isFalse();
    }

    private static JsonMapper mapperWrappingDeserializersIn(
        java.util.function.Function<ValueDeserializer<?>, ValueDeserializer<?>> wrapper) {
      ValueDeserializerModifier modifier =
          new ValueDeserializerModifier() {
            private static final long serialVersionUID = 1L;

            @Override
            public ValueDeserializer<?> modifyDeserializer(
                DeserializationConfig config,
                BeanDescription.Supplier beanDescRef,
                ValueDeserializer<?> deserializer) {
              return wrapper.apply(deserializer);
            }
          };
      return builderWithModule()
          .addModule(new SimpleModule("wrapping").setDeserializerModifier(modifier))
          .build();
    }

    static final class Delegating extends DelegatingDeserializer {

      Delegating(ValueDeserializer<?> delegate) {
        super(delegate);
      }

      @Override
      protected ValueDeserializer<?> newDelegatingInstance(ValueDeserializer<?> newDelegate) {
        return new Delegating(newDelegate);
      }
    }

    static final class Forwarding extends ValueDeserializer<Object> {

      private final ValueDeserializer<?> delegate;

      Forwarding(ValueDeserializer<?> delegate) {
        this.delegate = delegate;
      }

      @Override
      public Object deserialize(JsonParser p, DeserializationContext ctxt) {
        return delegate.deserialize(p, ctxt);
      }
    }
  }

  @Nested
  class PolymorphicTyping {

    private final JsonMapper mapper =
        builderWithModule()
            .activateDefaultTyping(
                BasicPolymorphicTypeValidator.builder().allowIfSubType(Range.class).build(),
                DefaultTyping.JAVA_LANG_OBJECT)
            .build();

    record Untyped(Object value) {}

    @Test
    void writesRangeAsTypedScalar() {
      assertThat(mapper.writeValueAsString(new Untyped(Range.closed(1, 2))))
          .isEqualTo("{\"value\":[\"com.google.common.collect.Range\",\"[1..2]\"]}");
    }

    @Test
    void typedReadWithoutElementTypeFailsWithClearError() {
      String json = "{\"value\":[\"com.google.common.collect.Range\",\"[1..2]\"]}";
      assertThatThrownBy(() -> mapper.readValue(json, Untyped.class))
          .isInstanceOf(InvalidFormatException.class)
          .hasMessageContaining("No type adapter registered for: java.lang.Object");
    }
  }

  @Nested
  class FormatVisitor {

    @Test
    void describesRangeAsString() {
      JsonMapper mapper = builderWithModule().build();
      List<String> visited = new ArrayList<>();
      JsonFormatVisitorWrapper visitor =
          new JsonFormatVisitorWrapper.Base() {
            @Override
            public JsonStringFormatVisitor expectStringFormat(JavaType type) {
              visited.add("string");
              return null;
            }

            @Override
            public JsonAnyFormatVisitor expectAnyFormat(JavaType type) {
              visited.add("any");
              return null;
            }
          };

      mapper.acceptJsonFormatVisitor(mapper.constructType(INT_RANGE), visitor);

      assertThat(visited).containsExactly("string");
    }
  }

  @Nested
  class MapKeys {

    private static final TypeReference<Map<Range<Integer>, String>> BY_RANGE =
        new TypeReference<>() {};

    private final JsonMapper mapper = builderWithModule().build();

    @Test
    void writesKeysWithConfiguredInfinityStyle() {
      JsonMapper wordMapper =
          JsonMapper.builder()
              .addModule(
                  GuavaRangeParserModule.builder().infinityStyle(InfinityStyle.WORD_LOWER).build())
              .build();
      assertThat(wordMapper.writeValueAsString(Map.of(Range.atLeast(5), Range.atLeast(5))))
          .isEqualTo("{\"[5..+inf)\":\"[5..+inf)\"}");
    }

    @Test
    void readsKeys() {
      Map<Range<Integer>, String> map = mapper.readValue("{\"[1..2]\":\"x\"}", BY_RANGE);
      assertThat(map).containsExactly(Map.entry(Range.closed(1, 2), "x"));
    }

    @Test
    void keysRoundTrip() {
      Map<Range<Integer>, String> original = Map.of(Range.lessThan(10), "low");
      String json = mapper.writeValueAsString(original);
      assertThat(mapper.readValue(json, BY_RANGE)).isEqualTo(original);
    }

    @Test
    void leavesOtherKeyTypesAlone() {
      Map<Integer, String> map = mapper.readValue("{\"1\":\"x\"}", new TypeReference<>() {});
      assertThat(map).containsExactly(Map.entry(1, "x"));
    }

    @Test
    void invalidKeyFailsWithParseFailureAsCause() {
      assertThatThrownBy(() -> mapper.readValue("{\"nope\":\"x\"}", BY_RANGE))
          .isInstanceOf(InvalidFormatException.class)
          .hasMessageContaining("Invalid range format")
          .hasCauseInstanceOf(RangeParseException.class);
    }
  }

  @Nested
  class EmptyStringCoercion {

    @Test
    void emptyStringIsRejectedByDefault() {
      JsonMapper mapper = builderWithModule().build();
      assertThatThrownBy(() -> mapper.readValue("{\"range\":\"\"}", Holder.class))
          .isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void blankStringIsRejectedByDefault() {
      JsonMapper mapper = builderWithModule().build();
      assertThatThrownBy(() -> mapper.readValue("{\"range\":\"  \"}", Holder.class))
          .isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void emptyStringBecomesNullWhenFeatureIsEnabled() {
      JsonMapper mapper =
          builderWithModule()
              .enable(DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT)
              .build();
      assertThat(mapper.readValue("{\"range\":\"\"}", Holder.class).range()).isNull();
    }

    @Test
    void emptyStringBecomesNullWhenCoercedAsEmptyForRange() {
      JsonMapper mapper =
          builderWithModule()
              .withCoercionConfig(
                  Range.class,
                  config ->
                      config.setCoercion(CoercionInputShape.EmptyString, CoercionAction.AsEmpty))
              .build();
      assertThat(mapper.readValue("{\"range\":\"\"}", Holder.class).range()).isNull();
    }

    @Test
    void stringCoercionRulesDoNotApplyToNotation() {
      for (CoercionAction action :
          List.of(CoercionAction.Fail, CoercionAction.AsNull, CoercionAction.AsEmpty)) {
        JsonMapper mapper =
            builderWithModule()
                .withCoercionConfigDefaults(
                    config -> config.setCoercion(CoercionInputShape.String, action))
                .build();
        assertThat(mapper.readValue("\"[1..2]\"", INT_RANGE))
            .as("String coercion %s", action)
            .isEqualTo(Range.closed(1, 2));
      }
    }

    @Test
    void emptyStringGoesToTheParserWhenCoercionSaysTryConvert() {
      JsonMapper mapper =
          builderWithModule()
              .withCoercionConfig(
                  Range.class,
                  config ->
                      config.setCoercion(CoercionInputShape.EmptyString, CoercionAction.TryConvert))
              .build();
      assertThatThrownBy(() -> mapper.readValue("{\"range\":\"\"}", Holder.class))
          .isInstanceOf(InvalidFormatException.class)
          .hasMessageContaining("Range string cannot be empty");
    }

    @Test
    void blankStringBecomesNullWhenBlankIsAcceptedAsEmpty() {
      JsonMapper mapper =
          builderWithModule()
              .withCoercionConfig(
                  Range.class,
                  config ->
                      config
                          .setAcceptBlankAsEmpty(true)
                          .setCoercion(CoercionInputShape.EmptyString, CoercionAction.AsNull))
              .build();
      assertThat(mapper.readValue("{\"range\":\"  \"}", Holder.class).range()).isNull();
    }

    @Test
    void coercionSettingsDoNotAffectValidNotation() {
      JsonMapper mapper =
          builderWithModule()
              .enable(DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT)
              .build();
      assertThat(mapper.readValue("{\"range\":\"[1..2]\"}", Holder.class).range())
          .isEqualTo(Range.closed(1, 2));
    }
  }

  @Nested
  class Arrays {

    @Test
    void arrayIsRejectedByDefault() {
      JsonMapper mapper = builderWithModule().build();
      assertThatThrownBy(() -> mapper.readValue("{\"range\":[\"[1..2]\"]}", Holder.class))
          .isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void singleValueArrayIsUnwrappedWhenFeatureIsEnabled() {
      JsonMapper mapper =
          builderWithModule().enable(DeserializationFeature.UNWRAP_SINGLE_VALUE_ARRAYS).build();
      assertThat(mapper.readValue("{\"range\":[\"[1..2]\"]}", Holder.class).range())
          .isEqualTo(Range.closed(1, 2));
    }

    @Test
    void emptyArrayBecomesNullWhenFeatureIsEnabled() {
      JsonMapper mapper =
          builderWithModule()
              .enable(DeserializationFeature.ACCEPT_EMPTY_ARRAY_AS_NULL_OBJECT)
              .build();
      assertThat(mapper.readValue("{\"range\":[]}", Holder.class).range()).isNull();
    }
  }

  @Nested
  class FailureCause {

    @Test
    void invalidNotationKeepsParseFailureAsCause() {
      JsonMapper mapper = builderWithModule().build();
      assertThatThrownBy(() -> mapper.readValue("\"invalid\"", INT_RANGE))
          .isInstanceOf(InvalidFormatException.class)
          .cause()
          .isInstanceOf(RangeParseException.class)
          .hasMessageContaining("Invalid range format");
    }

    @Test
    void failingTypeAdapterIsReachableFromTheFailure() {
      RangeParser parser =
          RangeParser.builder()
              .registerType(
                  Label.class,
                  value -> {
                    throw new IllegalStateException("adapter failed on " + value);
                  })
              .build();
      JsonMapper mapper =
          JsonMapper.builder()
              .addModule(GuavaRangeParserModule.builder().parser(parser).build())
              .build();

      assertThatThrownBy(() -> mapper.readValue("\"[a..b]\"", new TypeReference<Range<Label>>() {}))
          .isInstanceOf(InvalidFormatException.class)
          .rootCause()
          .isInstanceOf(IllegalStateException.class)
          .hasMessage("adapter failed on a");
    }

    @Test
    void problemHandlerCanStillRecover() {
      JsonMapper mapper =
          builderWithModule()
              .addHandler(
                  new DeserializationProblemHandler() {
                    @Override
                    public Object handleWeirdStringValue(
                        DeserializationContext ctxt,
                        Class<?> targetType,
                        String valueToConvert,
                        String failureMsg) {
                      return Range.all();
                    }
                  })
              .build();
      assertThat(mapper.readValue("\"invalid\"", INT_RANGE)).isEqualTo(Range.all());
    }

    @Test
    void problemHandlerCanRecoverFromUnexpectedToken() {
      JsonMapper mapper =
          builderWithModule()
              .addHandler(
                  new DeserializationProblemHandler() {
                    @Override
                    public Object handleUnexpectedToken(
                        DeserializationContext ctxt,
                        JavaType targetType,
                        JsonToken t,
                        JsonParser p,
                        String failureMsg) {
                      return Range.all();
                    }
                  })
              .build();
      assertThat(mapper.readValue("123", INT_RANGE)).isEqualTo(Range.all());
    }

    @Test
    void problemHandlerCanRecoverFromInvalidKey() {
      JsonMapper mapper =
          builderWithModule()
              .addHandler(
                  new DeserializationProblemHandler() {
                    @Override
                    public Object handleWeirdKey(
                        DeserializationContext ctxt,
                        Class<?> rawKeyType,
                        String keyValue,
                        String failureMsg) {
                      return Range.all();
                    }
                  })
              .build();
      Map<Range<Integer>, String> map =
          mapper.readValue("{\"nope\":\"x\"}", new TypeReference<>() {});
      assertThat(map).containsExactly(Map.entry(Range.all(), "x"));
    }

    @Test
    void attachSetsMissingCause() {
      JacksonException failure = InvalidFormatException.from(null, "bad", "x", Range.class);
      IllegalStateException cause = new IllegalStateException("cause");

      assertThat(FailureCauses.attach(failure, cause)).isSameAs(failure).hasCause(cause);
    }

    @Test
    void attachKeepsExistingCauseAndSuppressesTheNewOne() {
      IllegalStateException original = new IllegalStateException("original");
      JacksonException failure =
          InvalidFormatException.from(null, "bad", "x", Range.class).withCause(original);

      IllegalStateException other = new IllegalStateException("other");

      assertThat(FailureCauses.attach(failure, other)).isSameAs(failure).hasCause(original);
      assertThat(failure.getSuppressed()).containsExactly(other);
    }

    @Test
    void attachSuppressesCauseWhenFailureCannotTakeOne() {
      JacksonException failure = DatabindException.from((JsonParser) null, "no", (Throwable) null);
      IllegalStateException cause = new IllegalStateException("cause");

      assertThat(FailureCauses.attach(failure, cause)).isSameAs(failure).hasNoCause();
      assertThat(failure.getSuppressed()).containsExactly(cause);
    }

    record Label(String text) implements Comparable<Label> {

      @Override
      public int compareTo(Label other) {
        return text.compareTo(other.text);
      }
    }
  }

  @Nested
  class JavaSerialization {

    @Test
    void mapperWithDefaultParserSurvivesSerialization() throws Exception {
      JsonMapper original =
          JsonMapper.builder()
              .addModule(
                  GuavaRangeParserModule.builder().infinityStyle(InfinityStyle.WORD_LOWER).build())
              .build();

      JsonMapper copy = (JsonMapper) deserialize(serialize(original));

      assertThat(copy.writeValueAsString(Range.atLeast(5))).isEqualTo("\"[5..+inf)\"");
      assertThat(copy.readValue("\"[1..2]\"", INT_RANGE)).isEqualTo(Range.closed(1, 2));
    }

    @Test
    void moduleWithDefaultParserKeepsItsConfiguration() throws Exception {
      GuavaRangeParserModule original =
          GuavaRangeParserModule.builder().infinityStyle(InfinityStyle.WORD_FULL).build();

      GuavaRangeParserModule copy = (GuavaRangeParserModule) deserialize(serialize(original));

      assertThat(copy.getInfinityStyle()).isEqualTo(InfinityStyle.WORD_FULL);
      assertThat(copy.getParser()).isNotNull();
    }

    @Test
    void moduleWithCustomParserIsNotSerializable() {
      GuavaRangeParserModule module =
          GuavaRangeParserModule.builder()
              .parser(RangeParser.builder().lenient(true).build())
              .build();

      assertThatThrownBy(() -> serialize(module))
          .isInstanceOf(NotSerializableException.class)
          .hasMessageContaining("GuavaRangeParserModule with a custom RangeParser");
    }

    @Test
    void streamNamingTheModuleDirectlyIsRejected() throws Exception {
      Method readObject =
          GuavaRangeParserModule.class.getDeclaredMethod("readObject", ObjectInputStream.class);
      readObject.setAccessible(true);
      GuavaRangeParserModule module = new GuavaRangeParserModule();

      assertThatThrownBy(() -> readObject.invoke(module, (ObjectInputStream) null))
          .isInstanceOf(InvocationTargetException.class)
          .cause()
          .isInstanceOf(InvalidObjectException.class)
          .hasMessageContaining("must be deserialized from its serialized form");
    }

    private static byte[] serialize(Object value) throws IOException {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
        out.writeObject(value);
      }
      return bytes.toByteArray();
    }

    private static Object deserialize(byte[] bytes) throws IOException, ClassNotFoundException {
      try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
        return in.readObject();
      }
    }
  }
}
