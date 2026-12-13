package io.github.neewrobert.guavarangeparser.jackson3;

import tools.jackson.core.JacksonException;

/** Keeps the original parse failure reachable from the exception Jackson raises for it. */
final class FailureCauses {

  private FailureCauses() {}

  /**
   * Sets {@code cause} as the cause of {@code failure}, unless it already has one.
   *
   * @param failure the exception raised by Jackson
   * @param cause the failure that led to it
   * @return {@code failure}
   */
  static JacksonException attach(JacksonException failure, Throwable cause) {
    if (failure.getCause() == null) {
      failure.withCause(cause);
    }
    return failure;
  }
}
